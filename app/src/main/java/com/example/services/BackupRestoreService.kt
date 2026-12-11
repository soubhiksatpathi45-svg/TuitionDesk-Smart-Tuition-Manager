package com.example.services

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.TuitionDeskDatabase
import com.example.utils.DateUtils
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupMetadata(
    val appName: String,
    val appVersion: String,
    val databaseVersion: Int,
    val createdAt: String,
    val encrypted: Boolean,
    val studentCount: Int,
    val invoiceCount: Int,
    val paymentCount: Int,
    val dbSha256: String
)

data class BackupValidationResult(
    val isValid: Boolean,
    val metadata: BackupMetadata? = null,
    val errorMessage: String? = null,
    val requiresPassword: Boolean = false
)

object BackupRestoreService {

    private const val ENTRY_DB = "tuitiondesk.db"
    private const val ENTRY_DB_ENC = "tuitiondesk.db.enc"
    private const val ENTRY_METADATA = "metadata.json"
    private const val ENTRY_SETTINGS = "settings.json"

    fun defaultBackupFileName(): String = "TuitionDesk_Backup_${DateUtils.todayIso()}.zip"

    fun uniqueLocalBackupFileName(): String {
        val stamp = DateUtils.nowIso().replace(":", "").replace("T", "_")
        return "TuitionDesk_Backup_${stamp}.zip"
    }

    /**
     * Creates a validated ZIP backup containing SQLite DB, settings JSON, and metadata JSON.
     * Supports optional AES-256-GCM password encryption.
     * Never reports success until the ZIP file has been written AND re-validated on disk.
     */
    fun createBackupToFile(
        context: Context,
        targetFile: File,
        password: String? = null
    ): BackupMetadata {
        val dbFile = context.getDatabasePath(TuitionDeskDatabase.DATABASE_NAME)
        if (!dbFile.exists()) {
            // Ensure Room creates the SQLite database file on disk before exporting
            TuitionDeskDatabase.getInstance(context).openHelper.writableDatabase
        }
        require(dbFile.exists()) { "Database file does not exist yet." }

        // Checkpoint & close safely so DB file on disk is 100% consistent
        TuitionDeskDatabase.checkpointAndClose()

        val rawDbBytes = dbFile.readBytes()
        val counts = inspectSqliteCounts(dbFile)
        val settingsJson = exportSettingsJsonFromFile(dbFile)
        val sha256 = sha256Hex(rawDbBytes)
        val isEncrypted = !password.isNullOrEmpty()

        val metadata = BackupMetadata(
            appName = "TuitionDesk",
            appVersion = "1.0.0",
            databaseVersion = TuitionDeskDatabase.DATABASE_VERSION,
            createdAt = DateUtils.nowIso(),
            encrypted = isEncrypted,
            studentCount = counts.first,
            invoiceCount = counts.second,
            paymentCount = counts.third,
            dbSha256 = sha256
        )

        val metaJson = JSONObject().apply {
            put("appName", metadata.appName)
            put("appVersion", metadata.appVersion)
            put("databaseVersion", metadata.databaseVersion)
            put("createdAt", metadata.createdAt)
            put("encrypted", metadata.encrypted)
            put("studentCount", metadata.studentCount)
            put("invoiceCount", metadata.invoiceCount)
            put("paymentCount", metadata.paymentCount)
            put("dbSha256", metadata.dbSha256)
        }.toString(2)

        targetFile.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(targetFile))).use { zos ->
            val dbEntryName = if (isEncrypted) ENTRY_DB_ENC else ENTRY_DB
            val dbPayload = if (isEncrypted) encryptBytes(rawDbBytes, password!!) else rawDbBytes
            zos.putNextEntry(ZipEntry(dbEntryName))
            zos.write(dbPayload)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry(ENTRY_SETTINGS))
            zos.write(settingsJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry(ENTRY_METADATA))
            zos.write(metaJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        // Verify the written backup before claiming success
        val validation = validateBackupFile(context, targetFile, password)
        if (!validation.isValid) {
            targetFile.delete()
            throw IllegalStateException("Backup verification failed: ${validation.errorMessage}")
        }
        return metadata
    }

    fun copyFileToUri(context: Context, sourceFile: File, destinationUri: Uri) {
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Unable to open chosen save location.")
    }

    fun getDisplayFileName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        } catch (_: Exception) {
            // Fall back to URI path segment on restricted OEM document providers
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "TuitionDesk_Backup.zip"
    }

    fun cleanupOldTempFiles(context: Context) {
        val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
        context.cacheDir.listFiles { f ->
            f.name.startsWith("restore_candidate_") && f.lastModified() < cutoff
        }?.forEach { runCatching { it.delete() } }
    }

    fun copyUriToTempFile(context: Context, uri: Uri): File {
        cleanupOldTempFiles(context)
        val tempFile = File(context.cacheDir, "restore_candidate_${System.currentTimeMillis()}.zip")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { out ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Unable to read selected backup file.")
        return tempFile
    }

    /**
     * Quickly reads only metadata.json from a backup archive for display in lists
     * without decrypting or extracting the database.
     */
    fun readBackupSummary(zipFile: File): BackupMetadata? {
        if (!zipFile.exists() || zipFile.length() < 4L || !hasZipSignature(zipFile)) return null
        return try {
            var metadataBytes: ByteArray? = null
            var hasEncryptedDb = false
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val leaf = normalizeZipLeafName(entry.name)
                    if (leaf == ENTRY_METADATA) {
                        metadataBytes = readAllBytes(zis)
                    } else if (leaf == ENTRY_DB_ENC) {
                        hasEncryptedDb = true
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            val bytes = metadataBytes ?: return null
            val metaJson = JSONObject(String(bytes, Charsets.UTF_8))
            val appName = metaJson.optString("appName", "")
            if (appName != "TuitionDesk") return null
            BackupMetadata(
                appName = appName,
                appVersion = metaJson.optString("appVersion", ""),
                databaseVersion = metaJson.optInt("databaseVersion", 0),
                createdAt = metaJson.optString("createdAt", ""),
                encrypted = metaJson.optBoolean("encrypted", hasEncryptedDb),
                studentCount = metaJson.optInt("studentCount", 0),
                invoiceCount = metaJson.optInt("invoiceCount", 0),
                paymentCount = metaJson.optInt("paymentCount", 0),
                dbSha256 = metaJson.optString("dbSha256", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun deleteLocalBackup(context: Context, file: File): Boolean {
        return try {
            val backupsRoot = File(context.filesDir, "backups").canonicalFile
            val target = file.canonicalFile
            if (target.parentFile == backupsRoot && target.exists()) {
                target.delete()
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun hasZipSignature(file: File): Boolean {
        return try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                val read = fis.read(header)
                read >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Validates against ZIP slip and returns the normalized leaf file name,
     * returning null for directory entries or macOS resource metadata entries.
     * Throws SecurityException if path traversal is detected.
     */
    private fun normalizeZipLeafName(rawName: String): String? {
        if (rawName.contains("..") || rawName.startsWith("/") || rawName.startsWith("\\")) {
            throw SecurityException("Invalid archive path detected.")
        }
        val normalized = rawName.replace('\\', '/')
        if (normalized.endsWith("/") || normalized.startsWith("__MACOSX/") || normalized.contains("/__MACOSX/")) {
            return null
        }
        return normalized.substringAfterLast('/')
    }

    /**
     * Validates ZIP structure, metadata, optional password decryption, SHA-256 checksum,
     * SQLite integrity check, and presence of all 11 required TuitionDesk tables.
     */
    fun validateBackupFile(
        context: Context,
        zipFile: File,
        password: String? = null
    ): BackupValidationResult {
        if (!zipFile.exists() || zipFile.length() == 0L) {
            return BackupValidationResult(false, errorMessage = "Backup file is empty or missing.")
        }
        if (!hasZipSignature(zipFile)) {
            return BackupValidationResult(
                false,
                errorMessage = "Selected file is not a valid TuitionDesk .zip backup file."
            )
        }

        val tempDir = File(context.cacheDir, "val_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var metadataBytes: ByteArray? = null
            var dbBytes: ByteArray? = null
            var hasEncryptedDb = false

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val leaf = try {
                        normalizeZipLeafName(entry.name)
                    } catch (se: SecurityException) {
                        return BackupValidationResult(false, errorMessage = se.message ?: "Invalid archive path detected.")
                    }
                    when (leaf) {
                        ENTRY_METADATA -> metadataBytes = readAllBytes(zis)
                        ENTRY_DB -> dbBytes = readAllBytes(zis)
                        ENTRY_DB_ENC -> {
                            hasEncryptedDb = true
                            dbBytes = readAllBytes(zis)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (metadataBytes == null || dbBytes == null) {
                return BackupValidationResult(
                    false,
                    errorMessage = "Not a valid TuitionDesk backup archive (missing database or metadata)."
                )
            }

            val metaJson = JSONObject(String(metadataBytes!!, Charsets.UTF_8))
            val metadata = BackupMetadata(
                appName = metaJson.optString("appName", ""),
                appVersion = metaJson.optString("appVersion", ""),
                databaseVersion = metaJson.optInt("databaseVersion", 0),
                createdAt = metaJson.optString("createdAt", ""),
                encrypted = metaJson.optBoolean("encrypted", hasEncryptedDb),
                studentCount = metaJson.optInt("studentCount", 0),
                invoiceCount = metaJson.optInt("invoiceCount", 0),
                paymentCount = metaJson.optInt("paymentCount", 0),
                dbSha256 = metaJson.optString("dbSha256", "")
            )

            if (metadata.appName != "TuitionDesk") {
                return BackupValidationResult(false, errorMessage = "Backup does not belong to TuitionDesk.")
            }
            if (metadata.databaseVersion <= 0 || metadata.databaseVersion > TuitionDeskDatabase.DATABASE_VERSION) {
                return BackupValidationResult(
                    false,
                    metadata = metadata,
                    errorMessage = "Unsupported database version (${metadata.databaseVersion})."
                )
            }

            if (metadata.encrypted && password.isNullOrEmpty()) {
                return BackupValidationResult(
                    isValid = false,
                    metadata = metadata,
                    errorMessage = "This backup is password-protected. Please enter the password.",
                    requiresPassword = true
                )
            }

            val decryptedDbBytes = if (metadata.encrypted) {
                try {
                    decryptBytes(dbBytes!!, password!!)
                } catch (_: Exception) {
                    return BackupValidationResult(
                        isValid = false,
                        metadata = metadata,
                        errorMessage = "Incorrect backup password or corrupted encrypted file.",
                        requiresPassword = true
                    )
                }
            } else {
                dbBytes!!
            }

            if (metadata.dbSha256.isNotBlank() && sha256Hex(decryptedDbBytes) != metadata.dbSha256) {
                return BackupValidationResult(false, metadata, "Checksum mismatch: backup file is corrupted.")
            }

            // Write extracted DB to temp file and verify SQLite integrity & schema
            val tempDb = File(tempDir, "check.db")
            tempDb.writeBytes(decryptedDbBytes)
            val schemaCheck = validateSqliteSchema(tempDb)
            if (schemaCheck != null) {
                return BackupValidationResult(false, metadata, schemaCheck)
            }

            return BackupValidationResult(isValid = true, metadata = metadata)
        } catch (e: Exception) {
            return BackupValidationResult(false, errorMessage = "Invalid ZIP archive: ${e.message}")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    /**
     * Restores a validated backup:
     * 1. Validates archive & schema
     * 2. Creates automatic safety backup of current database
     * 3. Closes Room safely, replaces DB file, deletes journal/WAL files
     * 4. Reopens Room cleanly via TuitionDeskDatabase.getInstance(context)
     */
    fun restoreFromBackupFile(
        context: Context,
        zipFile: File,
        password: String? = null
    ): BackupMetadata {
        val validation = validateBackupFile(context, zipFile, password)
        if (!validation.isValid || validation.metadata == null) {
            throw IllegalArgumentException(validation.errorMessage ?: "Invalid backup file.")
        }

        // 1. Create automatic safety backup before replacement
        val backupsDir = File(context.filesDir, "backups").apply { mkdirs() }
        val currentDb = context.getDatabasePath(TuitionDeskDatabase.DATABASE_NAME)
        if (currentDb.exists()) {
            val safetyFile = File(backupsDir, "Safety_PreRestore_${System.currentTimeMillis()}.zip")
            try {
                createBackupToFile(context, safetyFile, null)
            } catch (_: Exception) {
                // Continue even if current DB was freshly empty
            }
        }

        // 2. Extract target DB bytes
        var extractedBytes: ByteArray? = null
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val leaf = normalizeZipLeafName(entry.name)
                if (leaf == ENTRY_DB || leaf == ENTRY_DB_ENC) {
                    extractedBytes = readAllBytes(zis)
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val rawExtracted = extractedBytes ?: throw IllegalStateException("Backup database entry could not be read.")
        val finalDbBytes = if (validation.metadata.encrypted) {
            decryptBytes(rawExtracted, password!!)
        } else {
            rawExtracted
        }

        // 3. Close Room, swap database safely
        TuitionDeskDatabase.checkpointAndClose()

        currentDb.parentFile?.mkdirs()
        File("${currentDb.path}-wal").delete()
        File("${currentDb.path}-shm").delete()
        File("${currentDb.path}-journal").delete()

        val tempTarget = File("${currentDb.path}.restoring")
        tempTarget.writeBytes(finalDbBytes)
        if (currentDb.exists()) currentDb.delete()
        if (!tempTarget.renameTo(currentDb)) {
            currentDb.writeBytes(finalDbBytes)
            tempTarget.delete()
        }

        // 4. Reopen database so Room validates & runs any migrations if needed
        val reopened = TuitionDeskDatabase.getInstance(context)
        reopened.openHelper.writableDatabase // trigger open
        return validation.metadata
    }

    private fun validateSqliteSchema(dbFile: File): String? {
        var sqDb: SQLiteDatabase? = null
        return try {
            sqDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
            sqDb.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    return "SQLite integrity check failed."
                }
            }
            val tables = mutableSetOf<String>()
            sqDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { cursor ->
                while (cursor.moveToNext()) tables.add(cursor.getString(0))
            }
            val missing = TuitionDeskDatabase.REQUIRED_TABLES - tables
            if (missing.isNotEmpty()) {
                return "Backup database is missing required tables: ${missing.joinToString(", ")}"
            }
            null
        } catch (e: Exception) {
            "Corrupted SQLite database: ${e.message}"
        } finally {
            sqDb?.close()
        }
    }

    private fun inspectSqliteCounts(dbFile: File): Triple<Int, Int, Int> {
        var sqDb: SQLiteDatabase? = null
        return try {
            sqDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
            val students = queryCount(sqDb, "students")
            val invoices = queryCount(sqDb, "fee_invoices")
            val payments = queryCount(sqDb, "payments")
            Triple(students, invoices, payments)
        } catch (_: Exception) {
            Triple(0, 0, 0)
        } finally {
            sqDb?.close()
        }
    }

    private fun exportSettingsJsonFromFile(dbFile: File): String {
        val json = JSONObject()
        var sqDb: SQLiteDatabase? = null
        try {
            sqDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
            sqDb.rawQuery("SELECT key, value FROM app_settings", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val key = cursor.getString(0)
                    // Exclude PIN hash/salt from plain JSON export for safety (still safely inside SQLite DB)
                    if (key != "pin_hash" && key != "pin_salt") {
                        json.put(key, cursor.getString(1))
                    }
                }
            }
        } catch (_: Exception) {
            // Empty settings
        } finally {
            sqDb?.close()
        }
        return json.toString(2)
    }

    private fun queryCount(db: SQLiteDatabase, table: String): Int {
        return db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private fun readAllBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var len = input.read(buf)
        while (len > 0) {
            out.write(buf, 0, len)
            len = input.read(buf)
        }
        return out.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun encryptBytes(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plain)
        return salt + iv + ciphertext
    }

    private fun decryptBytes(encrypted: ByteArray, password: String): ByteArray {
        require(encrypted.size > 28) { "Invalid encrypted payload" }
        val salt = encrypted.copyOfRange(0, 16)
        val iv = encrypted.copyOfRange(16, 28)
        val ciphertext = encrypted.copyOfRange(28, encrypted.size)
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
