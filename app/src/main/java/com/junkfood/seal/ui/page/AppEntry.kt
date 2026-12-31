package com.junkfood.seal.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.animatedComposable
import com.junkfood.seal.ui.common.arg
import com.junkfood.seal.ui.common.id
import com.junkfood.seal.ui.common.slideInVerticallyComposable
import com.junkfood.seal.ui.page.browser.BrowserPage
import com.junkfood.seal.ui.page.command.TaskListPage
import com.junkfood.seal.ui.page.command.TaskLogPage
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.hidden.HiddenContentPage
import com.junkfood.seal.ui.page.home.HomePage
import com.junkfood.seal.ui.page.onboarding.OnboardingScreen
import com.junkfood.seal.ui.page.settings.SettingsPage
import com.junkfood.seal.ui.page.settings.about.AboutPage
import com.junkfood.seal.ui.page.settings.about.CreditsPage
import com.junkfood.seal.ui.page.settings.about.CryptoDonationPage
import com.junkfood.seal.ui.page.settings.about.SponsorsPage
import com.junkfood.seal.ui.page.settings.about.SupportDeveloperPage
import com.junkfood.seal.ui.page.settings.about.UpdatePage
import com.junkfood.seal.ui.page.settings.appearance.AppearancePreferences
import com.junkfood.seal.ui.page.settings.appearance.DarkThemePreferences
import com.junkfood.seal.ui.page.settings.appearance.LanguagePage
import com.junkfood.seal.ui.page.settings.command.TemplateEditPage
import com.junkfood.seal.ui.page.settings.command.TemplateListPage
import com.junkfood.seal.ui.page.settings.directory.DownloadDirectoryPreferences
import com.junkfood.seal.ui.page.settings.format.DownloadFormatPreferences
import com.junkfood.seal.ui.page.settings.format.SubtitlePreference
import com.junkfood.seal.ui.page.settings.general.GeneralDownloadPreferences
import com.junkfood.seal.ui.page.settings.interaction.InteractionPreferencePage
import com.junkfood.seal.ui.page.settings.network.CookieProfilePage
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.settings.network.CountryAccessPage
import com.junkfood.seal.ui.page.settings.network.NetworkPreferences
import com.junkfood.seal.ui.page.settings.sealplus.SealPlusExtrasPage
import com.junkfood.seal.ui.page.settings.security.SecuritySettingsPage
import com.junkfood.seal.ui.page.settings.troubleshooting.TroubleShootingPage
import com.junkfood.seal.ui.page.tools.BatchUrlImportPage
import com.junkfood.seal.ui.page.tools.CommentDetailPage
import com.junkfood.seal.ui.page.tools.CommentDownloadPage
import com.junkfood.seal.ui.page.tools.MoreToolsPage
import com.junkfood.seal.ui.page.tools.ThumbnailDownloadPage
import com.junkfood.seal.ui.page.tools.VideoInfoDetailPage
import com.junkfood.seal.ui.page.tools.VideoInfoDownloadPage
import com.junkfood.seal.ui.page.videolist.VideoListPage
import com.junkfood.seal.util.DownloadType
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private const val TAG = "HomeEntry"

@Composable
fun AppEntry(dialogViewModel: DownloadDialogViewModel) {

    val navController = rememberNavController()
    val context = LocalContext.current
    val view = LocalView.current
    val windowWidth = LocalWindowWidthState.current
    val sheetState by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val cookiesViewModel: CookiesViewModel = koinViewModel()

    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    // Only pop to Home while the configure sheet is actually visible. sheetState stays Configure
    // after the sheet is hidden, which used to close any screen opened later (e.g. the browser).
    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    if (sheetState is DownloadDialogViewModel.SheetState.Configure &&
        sheetValue == DownloadDialogViewModel.SheetValue.Expanded
    ) {
        if (navController.currentDestination?.route != Route.HOME) {
            navController.popBackStack(route = Route.HOME, inclusive = false, saveState = true)
        }
    }

    // Only Home reads the shared link and opens the sheet, so a link that arrives while another
    // page is open has to bring Home back first.
    val sharedUrl by dialogViewModel.sharedUrlFlow.collectAsStateWithLifecycle()
    LaunchedEffect(sharedUrl) {
        if (sharedUrl.isNotBlank() && navController.currentDestination?.route != Route.HOME) {
            navController.popBackStack(route = Route.HOME, inclusive = false)
        }
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    // The same function each time: with a new one, the list of all pages below would be built again
    // for each change of the page.
    val navigateTo: (TopDestination) -> Unit =
        remember(navController, view) {
            { destination ->
                view.slightHapticFeedback()
                if (destination.route != navController.currentDestination?.route) {
                    // The settings have pages of their own, and what is saved belongs to all of them.
                    val route =
                        if (destination == TopDestination.Settings) Route.SETTINGS
                        else destination.route
                    navController.navigate(route) {
                        // Each page keeps its place while the user looks at another one.
                        popUpTo(route = Route.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }

    // The formats of a video and the like cover the whole screen, although Home is below them.
    val selection by dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle()

    AppNavigation(
        current =
            if (selection == DownloadDialogViewModel.SelectionState.Idle)
                TopDestination.of(currentRoute)
            else null,
        windowWidth = windowWidth,
        onNavigate = navigateTo,
    ) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            NavHost(
                modifier = Modifier.align(Alignment.Center),
                navController = navController,
                startDestination = Route.HOME,
            ) {
                animatedComposable(Route.HOME) {
                    HomePage(
                        dialogViewModel = dialogViewModel,
                        onNavigateToCookieGeneratorPage = { url ->
                            cookiesViewModel.setEditingProfile(
                                CookieProfile(id = 0, url = url, content = "")
                            )
                            navController.navigate(Route.COOKIE_GENERATOR_WEBVIEW) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToDownloads = { navigateTo(TopDestination.Downloads) },
                        onNavigateToSupport = {
                            view.slightHapticFeedback()
                            navController.navigate(Route.DONATE) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToBatchUrlImport = {
                            navController.navigate(Route.BATCH_URL_IMPORT) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToVideoInfoDownload = {
                            navController.navigate(Route.VIDEO_INFO_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToBrowser = {
                            view.slightHapticFeedback()
                            navController.navigate(Route.BROWSER) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToThumbnailDownload = {
                            navController.navigate(Route.THUMBNAIL_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToCommentDownload = {
                            navController.navigate(Route.COMMENT_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                        onDownloadSubtitles = {
                            dialogViewModel.postAction(
                                DownloadDialogViewModel.Action.ShowSheet(type = DownloadType.Subtitles)
                            )
                        },
                    )
                }
                animatedComposable(Route.DOWNLOADS) {
                    VideoListPage(onNavigateToHiddenContent = { navController.navigate(Route.HIDDEN_CONTENT) })
                }
                animatedComposable(Route.TASK_LIST) {
                    TaskListPage(
                        onNavigateBack = onNavigateBack,
                        onNavigateToDetail = { navController.navigate(Route.TASK_LOG id it) },
                    )
                }
                animatedComposable(Route.MORE_TOOLS) {
                    MoreToolsPage(
                        onNavigateToBrowser = {
                            navController.navigate(Route.BROWSER) { launchSingleTop = true }
                        },
                        onNavigateToCustomCommands = {
                            navController.navigate(Route.TASK_LIST) { launchSingleTop = true }
                        },
                        onDownloadSubtitles = {
                            // The sheet belongs to Home.
                            navController.popBackStack(route = Route.HOME, inclusive = false)
                            dialogViewModel.postAction(
                                DownloadDialogViewModel.Action.ShowSheet(type = DownloadType.Subtitles)
                            )
                        },
                        onNavigateToBatchUrlImport = {
                            navController.navigate(Route.BATCH_URL_IMPORT) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToVideoInfoDownload = {
                            navController.navigate(Route.VIDEO_INFO_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToThumbnailDownload = {
                            navController.navigate(Route.THUMBNAIL_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToCommentDownload = {
                            navController.navigate(Route.COMMENT_DOWNLOAD) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                animatedComposable(Route.THUMBNAIL_DOWNLOAD) {
                    ThumbnailDownloadPage(onNavigateBack = onNavigateBack)
                }
                animatedComposable(Route.COMMENT_DOWNLOAD) {
                    CommentDownloadPage(
                        onNavigateBack = onNavigateBack,
                        onNavigateToDetail = {
                            navController.navigate(Route.COMMENT_DETAIL id it) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                slideInVerticallyComposable(
                    Route.COMMENT_DETAIL arg Route.COMMENT_SET_ID,
                    arguments = listOf(navArgument(Route.COMMENT_SET_ID) { type = NavType.IntType }),
                ) {
                    CommentDetailPage(
                        onNavigateBack = onNavigateBack,
                        commentSetId = it.arguments?.getInt(Route.COMMENT_SET_ID) ?: -1,
                    )
                }
                animatedComposable(Route.BATCH_URL_IMPORT) {
                    BatchUrlImportPage(
                        onNavigateBack = onNavigateBack,
                    )
                }
                animatedComposable(Route.VIDEO_INFO_DOWNLOAD) {
                    VideoInfoDownloadPage(
                        onNavigateBack = onNavigateBack,
                        onNavigateToDetail = {
                            navController.navigate(Route.VIDEO_INFO_DETAIL id it) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                slideInVerticallyComposable(
                    Route.VIDEO_INFO_DETAIL arg Route.VIDEO_INFO_ID,
                    arguments = listOf(navArgument(Route.VIDEO_INFO_ID) { type = NavType.IntType }),
                ) {
                    VideoInfoDetailPage(
                        onNavigateBack = onNavigateBack,
                        videoInfoId = it.arguments?.getInt(Route.VIDEO_INFO_ID) ?: -1,
                    )
                }
                slideInVerticallyComposable(
                    Route.TASK_LOG arg Route.TASK_HASHCODE,
                    arguments = listOf(navArgument(Route.TASK_HASHCODE) { type = NavType.IntType }),
                ) {
                    TaskLogPage(
                        onNavigateBack = onNavigateBack,
                        taskHashCode = it.arguments?.getInt(Route.TASK_HASHCODE) ?: -1,
                    )
                }

                animatedComposable(Route.BROWSER) {
                    BrowserPage(
                        onNavigateBack = onNavigateBack,
                        // The running downloads are there.
                        onShowDownloads = {
                            navController.popBackStack(route = Route.HOME, inclusive = false)
                        },
                        // Home shows the dialog. This page goes there for a shared link.
                        onDownloadPage = dialogViewModel::setSharedUrl,
                    )
                }

                settingsGraph(
                    onNavigateBack = onNavigateBack,
                    onNavigateTo = { route ->
                        navController.navigate(route = route) { launchSingleTop = true }
                    },
                    onDownloadPage = dialogViewModel::setSharedUrl,
                    cookiesViewModel = cookiesViewModel,
                )
            }

            AppUpdater()
            YtdlpUpdater()
        }
    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit,
    onDownloadPage: (String) -> Unit,
    cookiesViewModel: CookiesViewModel,
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        animatedComposable(Route.SETTINGS_PAGE) {
            SettingsPage(onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(onNavigateBack = { onNavigateBack() }) {
                onNavigateTo(Route.TEMPLATE)
            }
        }
        animatedComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        animatedComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        animatedComposable(Route.ABOUT) {
            AboutPage(
                onNavigateBack = onNavigateBack,
                onNavigateToCreditsPage = { onNavigateTo(Route.CREDITS) },
                onNavigateToUpdatePage = { onNavigateTo(Route.AUTO_UPDATE) },
                onNavigateToDonatePage = { onNavigateTo(Route.DONATE) },
                onNavigateToOnboarding = { onNavigateTo(Route.ONBOARDING) },
            )
        }
        animatedComposable(Route.DONATE) {
            SupportDeveloperPage(
                onNavigateBack = onNavigateBack,
                onNavigateToSponsors = { onNavigateTo(Route.SPONSORS) },
                onNavigateToCrypto = { onNavigateTo(Route.CRYPTO_DONATION) }
            )
        }
        animatedComposable(Route.SPONSORS) { SponsorsPage(onNavigateBack = onNavigateBack) }
        animatedComposable(Route.CRYPTO_DONATION) { CryptoDonationPage(onNavigateBack = onNavigateBack) }
        animatedComposable(Route.CREDITS) { CreditsPage(onNavigateBack) }
        animatedComposable(Route.AUTO_UPDATE) { UpdatePage(onNavigateBack) }
        animatedComposable(Route.APPEARANCE) {
            AppearancePreferences(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        animatedComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences { onNavigateBack() }
        }
        animatedComposable(Route.TEMPLATE) {
            TemplateListPage(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.TEMPLATE_EDIT id it)
            }
        }
        animatedComposable(
            Route.TEMPLATE_EDIT arg Route.TEMPLATE_ID,
            arguments = listOf(navArgument(Route.TEMPLATE_ID) { type = NavType.IntType }),
        ) {
            TemplateEditPage(onNavigateBack, it.arguments?.getInt(Route.TEMPLATE_ID) ?: -1)
        }
        animatedComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        animatedComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(
                navigateToCookieProfilePage = { onNavigateTo(Route.COOKIE_PROFILE) }
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COUNTRY_ACCESS) { CountryAccessPage(onNavigateBack) }
        animatedComposable(Route.COOKIE_PROFILE) {
            CookieProfilePage(
                cookiesViewModel = cookiesViewModel,
                navigateToCookieGeneratorPage = { onNavigateTo(Route.COOKIE_GENERATOR_WEBVIEW) },
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_GENERATOR_WEBVIEW) {
            val profile = remember { cookiesViewModel.stateFlow.value.editingCookieProfile }
            val downloader: DownloaderV2 = koinInject()
            BrowserPage(
                onNavigateBack = onNavigateBack,
                onDownloadPage = onDownloadPage,
                signInUrl = profile.url,
                onSignedIn = {
                    cookiesViewModel.useSignIn(profile.url) { downloader.retryAfterSignIn(profile.url) }
                },
            )
        }
        animatedComposable(Route.SEALPLUS_EXTRAS) {
            SealPlusExtrasPage(
                onNavigateBack = onNavigateBack,
                onNavigateToSecurity = { onNavigateTo(Route.SECURITY_SETTINGS) },
                onNavigateToHiddenContent = { onNavigateTo(Route.HIDDEN_CONTENT) },
                onNavigateToCountryAccess = { onNavigateTo(Route.COUNTRY_ACCESS) },
            )
        }
        animatedComposable(Route.HIDDEN_CONTENT) {
            HiddenContentPage(onNavigateBack = onNavigateBack)
        }
        animatedComposable(Route.SECURITY_SETTINGS) {
            SecuritySettingsPage(onBackPressed = onNavigateBack)
        }
        animatedComposable(Route.TROUBLESHOOTING) {
            TroubleShootingPage(onNavigateTo = onNavigateTo, onBack = onNavigateBack)
        }
        animatedComposable(Route.ONBOARDING) {
            OnboardingScreen(onFinish = onNavigateBack)
        }
    }
}
