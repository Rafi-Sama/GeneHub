package com.genehub.app.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.genehub.app.data.repository.GeneHubRepository
import com.genehub.app.data.session.SessionStore
import com.genehub.app.ui.auth.AuthScreen
import com.genehub.app.ui.auth.AuthViewModel
import com.genehub.app.ui.insights.InsightsScreen
import com.genehub.app.ui.insights.InsightsViewModel
import com.genehub.app.ui.outbreak.OutbreakScreen
import com.genehub.app.ui.outbreak.OutbreakViewModel
import com.genehub.app.ui.overview.OverviewScreen
import com.genehub.app.ui.overview.OverviewViewModel
import com.genehub.app.ui.profile.ProfileScreen
import com.genehub.app.ui.profile.ProfileViewModel
import com.genehub.app.ui.reports.ReportsScreen
import com.genehub.app.ui.reports.ReportsViewModel
import com.genehub.app.ui.specialists.SpecialistsScreen
import com.genehub.app.ui.specialists.SpecialistsViewModel
import com.genehub.app.ui.theme.LocalSemanticColors
import com.genehub.app.ui.tools.ResearcherToolsScreen
import com.genehub.app.ui.tools.ResearcherToolsViewModel
import com.genehub.app.ui.upload.UploadDnaScreen
import com.genehub.app.ui.upload.UploadDnaViewModel
import kotlinx.coroutines.launch

enum class Dest(val route: String, val label: String, val icon: ImageVector) {
    Overview("overview", "Home", Icons.Rounded.Home),
    Insights("insights", "Insights", Icons.Rounded.Biotech),
    Results("results", "Results", Icons.Rounded.Biotech),
    Upload("upload", "Upload", Icons.Rounded.CloudUpload),
    Specialists("specialists", "Doctors", Icons.Rounded.LocalHospital),
    Outbreak("outbreak", "Outbreak", Icons.Rounded.Public),
    Reports("reports", "Reports", Icons.Rounded.Description),
    Tools("tools", "Tools", Icons.Rounded.Build),
    Profile("profile", "Profile", Icons.Rounded.Person)
}

private fun tabsForCategory(category: String): List<Dest> = when (category.lowercase()) {
    "researcher" -> listOf(Dest.Overview, Dest.Outbreak, Dest.Reports, Dest.Tools, Dest.Profile)
    "caregiver" -> listOf(Dest.Overview, Dest.Upload, Dest.Results, Dest.Specialists, Dest.Profile)
    else -> listOf(Dest.Overview, Dest.Insights, Dest.Specialists, Dest.Reports, Dest.Profile)
}

@Suppress("UNCHECKED_CAST")
private fun <T : ViewModel> repoFactory(create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
    }

@Composable
fun GeneHubApp(
    repository: GeneHubRepository,
    sessionStore: SessionStore
) {
    val sessionToken by sessionStore.sessionToken.collectAsStateWithLifecycle()
    val isSignedIn = !sessionToken.isNullOrBlank()
    var wasSignedIn by rememberSaveable { mutableStateOf(isSignedIn) }
    var authEpoch by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(isSignedIn) {
        if (wasSignedIn && !isSignedIn) {
            authEpoch++
        }
        wasSignedIn = isSignedIn
    }

    Crossfade(targetState = isSignedIn, label = "authGate") { signedIn ->
        if (!signedIn) {
            val authVm: AuthViewModel = viewModel(
                key = "auth_$authEpoch",
                factory = repoFactory { AuthViewModel(repository) }
            )
            AuthScreen(viewModel = authVm)
        } else {
            AuthenticatedShell(repository = repository, sessionStore = sessionStore)
        }
    }
}

@Composable
private fun AuthenticatedShell(
    repository: GeneHubRepository,
    sessionStore: SessionStore
) {
    val accountCategory by sessionStore.accountCategory.collectAsStateWithLifecycle()
    val isResearcher = accountCategory == "researcher"
    val isCaregiver = accountCategory == "caregiver"
    val activeTabs = remember(accountCategory) { tabsForCategory(accountCategory) }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Dest.Overview.route
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val navigateTo: (Dest) -> Unit = { dest ->
        if (currentRoute != dest.route) {
            navController.navigate(dest.route) {
                popUpTo(Dest.Overview.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // If the user's real role arrives from /api/profile and differs from the active tab, return safely to Home.
    LaunchedEffect(activeTabs) {
        val allowedRoutes = (activeTabs.map { it.route } + listOf(Dest.Upload.route, Dest.Reports.route)).toSet()
        if (currentRoute !in allowedRoutes) {
            navController.navigate(Dest.Overview.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!useRail) Modifier.padding(bottom = 86.dp) else Modifier
                )
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            val railItemColors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                            activeTabs.forEach { dest ->
                                val label = if (dest == Dest.Overview && isResearcher) "Overview" else dest.label
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest) },
                                    icon = { Icon(dest.icon, contentDescription = label) },
                                    label = { Text(label) },
                                    colors = railItemColors
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = Dest.Overview.route
                        ) {
                            composable(Dest.Overview.route) {
                                val vm: OverviewViewModel = viewModel(factory = repoFactory { OverviewViewModel(repository) })
                                val quickLabel = when {
                                    isResearcher -> "Outbreak Map"
                                    isCaregiver -> "Reports"
                                    else -> "My Insights"
                                }
                                val quickDest = when {
                                    isResearcher -> Dest.Outbreak
                                    isCaregiver -> Dest.Reports
                                    else -> Dest.Insights
                                }
                                OverviewScreen(
                                    viewModel = vm,
                                    quickActionLabel = quickLabel,
                                    onQuickAction = { navigateTo(quickDest) }
                                )
                            }
                            composable(Dest.Insights.route) {
                                val vm: InsightsViewModel = viewModel(factory = repoFactory { InsightsViewModel(repository) })
                                InsightsScreen(viewModel = vm, isCaregiver = false)
                            }
                            composable(Dest.Results.route) {
                                val vm: InsightsViewModel = viewModel(factory = repoFactory { InsightsViewModel(repository) })
                                InsightsScreen(viewModel = vm, isCaregiver = true)
                            }
                            composable(Dest.Upload.route) {
                                val vm: UploadDnaViewModel = viewModel(
                                    key = "upload_$isResearcher",
                                    factory = repoFactory { UploadDnaViewModel(repository, isResearcher = isResearcher) }
                                )
                                UploadDnaScreen(
                                    viewModel = vm,
                                    isResearcher = isResearcher,
                                    onShowMessage = showMessage
                                )
                            }
                            composable(Dest.Specialists.route) {
                                val vm: SpecialistsViewModel = viewModel(
                                    key = "spec_$isCaregiver",
                                    factory = repoFactory { SpecialistsViewModel(repository, isCaregiver = isCaregiver) }
                                )
                                val defaultName = repository.cachedProfile.value?.fullName.orEmpty()
                                SpecialistsScreen(
                                    viewModel = vm,
                                    isCaregiver = isCaregiver,
                                    defaultPatientName = defaultName,
                                    onShowMessage = showMessage
                                )
                            }
                            composable(Dest.Outbreak.route) {
                                val vm: OutbreakViewModel = viewModel(factory = repoFactory { OutbreakViewModel(repository) })
                                OutbreakScreen(viewModel = vm)
                            }
                            composable(Dest.Reports.route) {
                                val vm: ReportsViewModel = viewModel(factory = repoFactory { ReportsViewModel(repository) })
                                ReportsScreen(viewModel = vm, onShowMessage = showMessage)
                            }
                            composable(Dest.Tools.route) {
                                val vm: ResearcherToolsViewModel = viewModel(
                                    factory = repoFactory { ResearcherToolsViewModel(repository) }
                                )
                                ResearcherToolsScreen(
                                    viewModel = vm,
                                    onOpenUpload = { navigateTo(Dest.Upload) },
                                    onShowMessage = showMessage
                                )
                            }
                            composable(Dest.Profile.route) {
                                val vm: ProfileViewModel = viewModel(factory = repoFactory { ProfileViewModel(repository) })
                                ProfileScreen(
                                    viewModel = vm,
                                    sessionStore = sessionStore,
                                    onShowMessage = showMessage
                                )
                            }
                        }
                    }
                }

                if (!useRail) {
                    FloatingGlassNavBar(
                        tabs = activeTabs,
                        currentRoute = currentRoute,
                        isResearcher = isResearcher,
                        onSelect = navigateTo,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassNavBar(
    tabs: List<Dest>,
    currentRoute: String,
    isResearcher: Boolean,
    onSelect: (Dest) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val shape = RoundedCornerShape(999.dp)

    val glassBrush = if (semantic.isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xD61D2227),
                Color(0xE813161A)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xE6FFFFFF),
                Color(0xD9F4F7F5)
            )
        )
    }

    val borderBrush = if (semantic.isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFF0F172A).copy(alpha = 0.10f)
            )
        )
    }

    Row(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = if (semantic.isDark) 20.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (semantic.isDark) 0.55f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (semantic.isDark) 0.6f else 0.22f)
            )
            .clip(shape)
            .background(glassBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { dest ->
            val selected = currentRoute == dest.route || (dest == Dest.Tools && currentRoute == Dest.Upload.route && isResearcher)
            val label = if (dest == Dest.Overview && isResearcher) "Overview" else dest.label

            val pillColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f) else Color.Transparent,
                animationSpec = tween(durationMillis = 180),
                label = "navPill"
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 180),
                label = "navColor"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(dest) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = label,
                        color = contentColor,
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}
