package com.example.ui

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AdaptiveLayoutInfo
import com.example.ui.components.LocalAdaptiveLayoutInfo
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.BatchDetailScreen
import com.example.ui.screens.BatchesScreen
import com.example.ui.screens.CollectPaymentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.FeeRemindersScreen
import com.example.ui.screens.FeesScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ReceiptPreviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentFormScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.screens.YouTubeTopProgressBar
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.TuitionDeskTheme

@Composable
fun TuitionDeskRoot(viewModel: TuitionViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val routeStack by viewModel.routeStack.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val showLaunchLoading by viewModel.showLaunchLoading.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val view = LocalView.current

    // Sync system status & navigation bar contrast across One UI, MIUI/HyperOS, ColorOS, FuntouchOS, Pixel, Motorola & ChromeOS
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            val useDarkIcons = !settings.darkMode && !isLocked && !showLaunchLoading
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    TuitionDeskTheme(darkTheme = settings.darkMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    // Hardware keyboard shortcuts for Android laptops, Chromebooks, Samsung DeX, and Tablets with keyboards
                    if (isLocked || showLaunchLoading || event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    when {
                        event.key == Key.Escape && routeStack.isNotEmpty() -> {
                            viewModel.navigateBack()
                            true
                        }
                        event.isAltPressed && event.key == Key.One -> {
                            viewModel.selectTab(MainTab.HOME); true
                        }
                        event.isAltPressed && event.key == Key.Two -> {
                            viewModel.selectTab(MainTab.STUDENTS); true
                        }
                        event.isAltPressed && event.key == Key.Three -> {
                            viewModel.selectTab(MainTab.FEES); true
                        }
                        event.isAltPressed && event.key == Key.Four -> {
                            viewModel.selectTab(MainTab.ATTENDANCE); true
                        }
                        event.isAltPressed && event.key == Key.Five -> {
                            viewModel.selectTab(MainTab.MORE); true
                        }
                        event.isCtrlPressed && event.key == Key.N -> {
                            viewModel.navigateTo(SubRoute.StudentForm(null)); true
                        }
                        event.isCtrlPressed && event.key == Key.P -> {
                            viewModel.navigateTo(SubRoute.CollectPayment()); true
                        }
                        event.isCtrlPressed && event.key == Key.R -> {
                            viewModel.navigateTo(SubRoute.FeeReminders); true
                        }
                        event.isCtrlPressed && event.key == Key.B -> {
                            viewModel.navigateTo(SubRoute.BackupRestore); true
                        }
                        event.isCtrlPressed && event.key == Key.Comma -> {
                            viewModel.navigateTo(SubRoute.Settings); true
                        }
                        else -> false
                    }
                }
        ) {
            if (isLocked) {
                PinLockScreen(onVerifyPin = { viewModel.unlockWithPin(it) })
            } else {
                val currentSubRoute = routeStack.lastOrNull()

                // Android Back button & Predictive Back handling when on non-Home root tabs
                BackHandler(enabled = currentSubRoute == null && selectedTab != MainTab.HOME) {
                    viewModel.navigateBack()
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val adaptiveInfo = remember(maxWidth, maxHeight) {
                        AdaptiveLayoutInfo.fromDimensions(maxWidth, maxHeight)
                    }

                    CompositionLocalProvider(LocalAdaptiveLayoutInfo provides adaptiveInfo) {
                        if (adaptiveInfo.isDesktop) {
                            // Android Laptops, Chromebooks, Samsung DeX, and Large Landscape Tablets (>= 1040dp)
                            DesktopWorkspaceShell(
                                viewModel = viewModel,
                                selectedTab = selectedTab,
                                routeStack = routeStack,
                                snackbarHostState = snackbarHostState,
                                academyName = settings.centreName.ifBlank { "TuitionDesk" }
                            )
                        } else {
                            // Handheld Phones (< 600dp), Foldables & Portrait/Landscape Tablets (600dp..1039dp)
                            MobileAndTabletShell(
                                viewModel = viewModel,
                                selectedTab = selectedTab,
                                routeStack = routeStack,
                                snackbarHostState = snackbarHostState,
                                useNavigationRail = adaptiveInfo.isMediumOrLarger,
                                showRailHeader = adaptiveInfo.heightDp >= 480.dp
                            )
                        }
                    }

                    if (isBusy) {
                        YouTubeTopProgressBar(
                            modifier = Modifier
                                .statusBarsPadding()
                                .align(Alignment.TopCenter)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showLaunchLoading,
                enter = fadeIn(animationSpec = tween(durationMillis = 0)),
                exit = fadeOut(animationSpec = tween(durationMillis = 260)) +
                    scaleOut(targetScale = 1.04f, animationSpec = tween(durationMillis = 260))
            ) {
                LoadingScreen(onFinished = { viewModel.onLaunchLoadingFinished() })
            }
        }
    }
}

@Composable
private fun DesktopWorkspaceShell(
    viewModel: TuitionViewModel,
    selectedTab: MainTab,
    routeStack: List<SubRoute>,
    snackbarHostState: SnackbarHostState,
    academyName: String
) {
    val activeSubRoute = routeStack.lastOrNull()
    val semantic = LocalSemanticColors.current

    PermanentNavigationDrawer(
        drawerContent = {
            PermanentDrawerSheet(
                modifier = Modifier
                    .width(256.dp)
                    .fillMaxHeight(),
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                windowInsets = WindowInsets.safeDrawing
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Brand header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuitiondesk_launcher_fg),
                            contentDescription = "TuitionDesk logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TuitionDesk",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = academyName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "WORKSPACE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )

                    MainTab.entries.forEach { tab ->
                        val selected = activeSubRoute == null && selectedTab == tab
                        NavigationDrawerItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .pointerHoverIcon(PointerIcon.Hand)
                                .testTag("nav_${tab.name.lowercase()}")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                        color = semantic.cardBorder
                    )

                    Text(
                        text = "TOOLS & REPORTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )

                    val shortcuts = remember {
                        listOf(
                            Triple("Fee Reminders", Icons.Filled.NotificationsActive, SubRoute.FeeReminders),
                            Triple("Batches", Icons.Filled.Class, SubRoute.Batches),
                            Triple("Reports", Icons.Filled.Assessment, SubRoute.Reports),
                            Triple("Expenses", Icons.Filled.ReceiptLong, SubRoute.Expenses),
                            Triple("Backup & Restore", Icons.Filled.Backup, SubRoute.BackupRestore),
                            Triple("Settings", Icons.Filled.Settings, SubRoute.Settings)
                        )
                    }

                    shortcuts.forEach { (label, icon, destination) ->
                        val isCurrent = activeSubRoute == destination
                        NavigationDrawerItem(
                            selected = isCurrent,
                            onClick = {
                                viewModel.selectTab(MainTab.MORE)
                                viewModel.navigateTo(destination)
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))
                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Keyboard Shortcuts",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ctrl+N New Student • Ctrl+P Pay\nCtrl+R Reminders • Esc Back",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            VerticalDivider(color = semantic.cardBorder, thickness = 1.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                AnimatedContent(
                    targetState = routeStack,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    contentKey = { stack -> stack.lastOrNull()?.toString() ?: "DESKTOP_ROOT" },
                    label = "desktop_content_transition"
                ) { activeStack ->
                    val route = activeStack.lastOrNull()
                    if (route != null) {
                        SubRouteHost(route = route, viewModel = viewModel)
                    } else {
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets.safeDrawing
                        ) { padding ->
                            TabContent(selectedTab, viewModel, padding)
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun MobileAndTabletShell(
    viewModel: TuitionViewModel,
    selectedTab: MainTab,
    routeStack: List<SubRoute>,
    snackbarHostState: SnackbarHostState,
    useNavigationRail: Boolean,
    showRailHeader: Boolean
) {
    val semantic = LocalSemanticColors.current

    AnimatedContent(
        targetState = routeStack,
        transitionSpec = {
            val isPushing = targetState.size >= initialState.size
            if (isPushing) {
                (slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { it / 6 }
                ) + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        targetOffsetX = { -it / 12 }
                    ) + fadeOut(tween(150)))
            } else {
                (slideInHorizontally(
                    animationSpec = tween(210, easing = FastOutSlowInEasing),
                    initialOffsetX = { -it / 10 }
                ) + fadeIn(tween(190))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        targetOffsetX = { it / 6 }
                    ) + fadeOut(tween(160)))
            }
        },
        contentKey = { stack -> stack.lastOrNull()?.toString() ?: "ROOT_TABS" },
        label = "root_subroute_transition"
    ) { activeStack ->
        val activeSubRoute = activeStack.lastOrNull()
        if (activeSubRoute != null) {
            // Render sub-screen directly without outer Scaffold wrapper to prevent double WindowInsets glitches
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .displayCutoutPadding()
            ) {
                SubRouteHost(route = activeSubRoute, viewModel = viewModel)

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        } else if (useNavigationRail) {
            // Foldables (Samsung Galaxy Z Fold, Pixel Fold, Oppo Find N), Tablets & Landscape wide screens (600dp..1039dp)
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .displayCutoutPadding()
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = if (showRailHeader) {
                            {
                                Image(
                                    painter = painterResource(id = R.drawable.tuitiondesk_launcher_fg),
                                    contentDescription = "TuitionDesk",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .padding(top = 6.dp, bottom = 10.dp)
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(
                                top = padding.calculateTopPadding(),
                                bottom = padding.calculateBottomPadding()
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val icon = tabIcon(tab, selected)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                    VerticalDivider(color = semantic.cardBorder, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 1140.dp)
                                .fillMaxWidth()
                        ) {
                            val railContentPadding = PaddingValues(
                                top = padding.calculateTopPadding(),
                                bottom = padding.calculateBottomPadding()
                            )
                            TabContent(selectedTab, viewModel, railContentPadding)
                        }
                    }
                }
            }
        } else {
            // Standard handheld phones across Poco, Redmi, Samsung, Realme, Oppo, Vivo, Pixel, Motorola
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val icon = tabIcon(tab, selected)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { padding ->
                TabContent(selectedTab, viewModel, padding)
            }
        }
    }
}

@Composable
private fun SubRouteHost(
    route: SubRoute,
    viewModel: TuitionViewModel
) {
    when (route) {
        is SubRoute.StudentDetail -> StudentDetailScreen(
            viewModel = viewModel,
            studentId = route.studentId,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.StudentForm -> StudentFormScreen(
            viewModel = viewModel,
            studentId = route.studentId,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.Batches -> BatchesScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.BatchDetail -> BatchDetailScreen(
            viewModel = viewModel,
            batchId = route.batchId,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.CollectPayment -> CollectPaymentScreen(
            viewModel = viewModel,
            preselectedStudentId = route.preselectedStudentId,
            preselectedInvoiceId = route.preselectedInvoiceId,
            onBack = { viewModel.navigateBack() },
            onReceiptReady = { paymentId ->
                viewModel.navigateBack()
                viewModel.navigateTo(SubRoute.ReceiptPreview(paymentId))
            }
        )
        is SubRoute.ReceiptPreview -> ReceiptPreviewScreen(
            viewModel = viewModel,
            paymentId = route.paymentId,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.Expenses -> ExpensesScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.Reports -> ReportsScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.Settings -> SettingsScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.BackupRestore -> BackupRestoreScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.FeeReminders -> FeeRemindersScreen(
            viewModel = viewModel,
            onBack = { viewModel.navigateBack() }
        )
        is SubRoute.About -> AboutScreen(
            onBack = { viewModel.navigateBack() }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    MainTab.STUDENTS -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
    MainTab.FEES -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    MainTab.ATTENDANCE -> if (selected) Icons.Filled.HowToReg else Icons.Outlined.HowToReg
    MainTab.MORE -> if (selected) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz
}

@Composable
private fun TabContent(
    selectedTab: MainTab,
    viewModel: TuitionViewModel,
    padding: PaddingValues
) {
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val offsetDivisor = 18
            (slideInHorizontally(
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                initialOffsetX = { if (forward) it / offsetDivisor else -it / offsetDivisor }
            ) + fadeIn(tween(190))) togetherWith
                (slideOutHorizontally(
                    animationSpec = tween(170, easing = FastOutSlowInEasing),
                    targetOffsetX = { if (forward) -it / offsetDivisor else it / offsetDivisor }
                ) + fadeOut(tween(140)))
        },
        label = "main_tab_transition"
    ) { targetTab ->
        when (targetTab) {
            MainTab.HOME -> DashboardScreen(viewModel, padding)
            MainTab.STUDENTS -> StudentsScreen(viewModel, padding)
            MainTab.FEES -> FeesScreen(viewModel, padding)
            MainTab.ATTENDANCE -> AttendanceScreen(viewModel, padding)
            MainTab.MORE -> MoreScreen(viewModel, padding)
        }
    }
}
