package com.glass.browser

import android.app.Activity
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassBrowserScreen(
    controller: BrowserController,
    settings: BrowserSettingsState
) {
    val startBackdropLayer = rememberGraphicsLayer()
    val activeTab = controller.activeTab
    val isOnStartPage = activeTab.url.isEmpty()
    val isDark = isSystemInDarkTheme()

    var showAddressBar by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAddLinkDialog by remember { mutableStateOf(false) }

    val useDarkGlass = isDark || isOnStartPage || settings.preset == GlassPreset.DARK
    val glassContentColor = if (useDarkGlass) Color.White else Color(0xFF111318)
    val glassTintColor = if (useDarkGlass) Color(0xFF131722) else Color(0xFFF5F7FB)

    // Use live AGSL backdrop ONLY on Start Page (never over WebView -> zero glitches!)
    val activeBackdrop: GraphicsLayer? = if (isOnStartPage) startBackdropLayer else null

    BackHandler(
        enabled = controller.fullscreenView != null ||
            showSettings ||
            showAddressBar ||
            showTabSwitcher ||
            showMenu ||
            !isOnStartPage
    ) {
        when {
            controller.fullscreenView != null -> controller.exitFullscreen()
            showSettings -> showSettings = false
            showAddressBar -> showAddressBar = false
            showMenu -> showMenu = false
            showTabSwitcher -> showTabSwitcher = false
            else -> controller.goBack()
        }
    }

    val view = LocalView.current
    DisposableEffect(controller.fullscreenView) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, view)
            if (controller.fullscreenView != null) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {}
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // 1. ОСНОВНОЙ КОНТЕНТ: Стартовая страница (с живым AGSL фоном) ИЛИ чистый WebView без лагов
        AnimatedContent(
            targetState = isOnStartPage,
            transitionSpec = {
                if (settings.springAnimations) {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)))
                        .togetherWith(fadeOut(tween(180)))
                } else {
                    fadeIn(tween(120)).togetherWith(fadeOut(tween(120)))
                }
            },
            label = "mainContentTransition",
            modifier = Modifier.fillMaxSize()
        ) { onStart ->
            if (onStart) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Wallpaper layer recorded for real-time AGSL Liquid Glass
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                startBackdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(startBackdropLayer)
                            }
                    ) {
                        NotMiWallpaper()
                    }

                    // Yandex-inspired clean Start Page (4-column lower grid + top status pill + quick chips)
                    NotMiStartPage(
                        controller = controller,
                        settings = settings,
                        backdropLayer = startBackdropLayer,
                        onOpenSettings = { showSettings = true },
                        onOpenSearch = { showAddressBar = true },
                        onOpenTabs = { showTabSwitcher = true },
                        onOpenMenu = { showMenu = true },
                        onAddLink = { showAddLinkDialog = true }
                    )
                }
            } else {
                // WebView renders 100% natively without GraphicsLayer.record -> ZERO flickering or black screens!
                key(activeTab.id) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                        factory = {
                            controller.getOrCreateWebView(activeTab.id).also { wv ->
                                (wv.parent as? ViewGroup)?.removeView(wv)
                            }
                        }
                    )
                }
            }
        }

        // 2. «ПАРЯЩАЯ» НИЖНЯЯ КАПСУЛА НА САЙТАХ (с iOS пружинной анимацией скрытия)
        AnimatedVisibility(
            visible = !isOnStartPage && controller.isBarVisible && !showAddressBar && !showTabSwitcher && !showSettings && controller.fullscreenView == null,
            enter = if (settings.springAnimations) {
                slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it + 40 } + fadeIn(tween(200))
            } else {
                slideInVertically { it } + fadeIn()
            },
            exit = slideOutVertically(animationSpec = tween(220)) { it + 40 } + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Главная стеклянная капсула
                LiquidGlassSurface(
                    settings = settings,
                    backdropLayer = null,
                    tintColor = glassTintColor,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .iosBouncyClick(
                                    enabled = activeTab.canGoBack || !isOnStartPage,
                                    springEnabled = settings.springAnimations,
                                    hapticsEnabled = settings.hapticsEnabled
                                ) { controller.goBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = glassContentColor.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .iosBouncyClick(
                                    springEnabled = settings.springAnimations,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    pressedScale = 0.97f
                                ) { showAddressBar = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (activeTab.url.startsWith("https://")) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = glassContentColor.copy(alpha = 0.65f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = formatHost(activeTab.url),
                                color = glassContentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .iosBouncyClick(
                                    springEnabled = settings.springAnimations,
                                    hapticsEnabled = settings.hapticsEnabled
                                ) { controller.reloadOrStop() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = "Обновить",
                                tint = glassContentColor.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (activeTab.isLoading && activeTab.progress in 1..99) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(activeTab.progress / 100f)
                                .height(2.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF1A6BFF), Color(0xFF00B4FF))
                                    )
                                )
                        )
                    }
                }

                // Кнопка вкладок
                LiquidGlassSurface(
                    settings = settings,
                    backdropLayer = null,
                    tintColor = glassTintColor,
                    modifier = Modifier
                        .size(54.dp)
                        .iosBouncyClick(
                            springEnabled = settings.springAnimations,
                            hapticsEnabled = settings.hapticsEnabled
                        ) {
                            showMenu = false
                            showTabSwitcher = true
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(1.7.dp, glassContentColor.copy(alpha = 0.9f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = controller.tabs.size.toString(),
                                color = glassContentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Кнопка меню
                LiquidGlassSurface(
                    settings = settings,
                    backdropLayer = null,
                    tintColor = glassTintColor,
                    modifier = Modifier
                        .size(54.dp)
                        .iosBouncyClick(
                            springEnabled = settings.springAnimations,
                            hapticsEnabled = settings.hapticsEnabled
                        ) { showMenu = !showMenu }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Меню",
                            tint = glassContentColor.copy(alpha = 0.92f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 3. ОВЕРЛЕЙ БЫСТРОГО МЕНЮ (iOS spring sheet)
        AnimatedVisibility(
            visible = showMenu,
            enter = fadeIn(tween(180)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            ) { it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { showMenu = false }
            ) {
                LiquidGlassSurface(
                    settings = settings,
                    backdropLayer = activeBackdrop,
                    tintColor = glassTintColor,
                    tintAlphaMultiplier = 1.25f,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 82.dp)
                        .fillMaxWidth()
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(glassContentColor.copy(alpha = 0.25f))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MenuActionChip(Icons.Rounded.Home, "Домой", glassContentColor, settings) {
                                controller.openHome()
                                showMenu = false
                            }
                            MenuActionChip(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                "Вперёд",
                                glassContentColor.copy(alpha = if (activeTab.canGoForward) 1f else 0.35f),
                                settings
                            ) {
                                controller.goForward()
                                showMenu = false
                            }
                            MenuActionChip(Icons.Rounded.Tune, "Стекло", glassContentColor, settings) {
                                showMenu = false
                                showSettings = true
                            }
                            MenuActionChip(Icons.Rounded.DeleteOutline, "Очистить", glassContentColor, settings) {
                                controller.clearBrowsingData()
                                showMenu = false
                            }
                        }

                        MenuToggleRow(
                            icon = Icons.Rounded.Shield,
                            title = "Блокировка рекламы",
                            subtitle = "Фильтрация рекламных доменов",
                            checked = controller.adBlockEnabled,
                            contentColor = glassContentColor,
                            onCheckedChange = {
                                controller.adBlockEnabled = it
                                if (!isOnStartPage) controller.reloadOrStop()
                            }
                        )

                        MenuToggleRow(
                            icon = Icons.Rounded.DesktopWindows,
                            title = "Версия для ПК",
                            subtitle = "Desktop User-Agent",
                            checked = controller.desktopMode,
                            contentColor = glassContentColor,
                            onCheckedChange = { controller.toggleDesktopMode() }
                        )
                    }
                }
            }
        }

        // 4. ОВЕРЛЕЙ ВВОДА АДРЕСА / ПОИСКА (iOS spring expand)
        AnimatedVisibility(
            visible = showAddressBar,
            enter = fadeIn(tween(160)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
            ) { it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 3 },
            modifier = Modifier.fillMaxSize()
        ) {
            GlassAddressOverlay(
                initialUrl = activeTab.url,
                settings = settings,
                backdropLayer = activeBackdrop,
                tintColor = glassTintColor,
                contentColor = glassContentColor,
                onSubmit = { query ->
                    controller.loadInput(query)
                    showAddressBar = false
                },
                onDismiss = { showAddressBar = false }
            )
        }

        // 5. ОВЕРЛЕЙ ПЕРЕКЛЮЧАТЕЛЯ ВКЛАДОК (iOS Safari zoom-in spring)
        AnimatedVisibility(
            visible = showTabSwitcher,
            enter = fadeIn(tween(200)) + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            GlassTabSwitcherOverlay(
                controller = controller,
                settings = settings,
                backdropLayer = activeBackdrop,
                onDismiss = { showTabSwitcher = false }
            )
        }

        // 6. ЭКРАН НАСТРОЕК БРАУЗЕРА И СТЕКЛА (iOS spring slide-up)
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(200)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            ) { it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it },
            modifier = Modifier.fillMaxSize()
        ) {
            GlassSettingsOverlay(
                settings = settings,
                backdropLayer = activeBackdrop,
                onDismiss = { showSettings = false }
            )
        }

        // 7. ДИАЛОГ ДОБАВЛЕНИЯ БЫСТРОЙ ССЫЛКИ
        if (showAddLinkDialog) {
            AddQuickLinkDialog(
                onAdd = { title, url ->
                    settings.addQuickLink(title, url)
                    showAddLinkDialog = false
                },
                onDismiss = { showAddLinkDialog = false }
            )
        }

        // 8. ПОЛНОЭКРАННОЕ ВИДЕО
        controller.fullscreenView?.let { videoView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        videoView
                    }
                )
            }
        }
    }
}

@Composable
private fun NotMiWallpaper() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0C0E14), Color(0xFF111520), Color(0xFF0A0C10))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x771A6BFF), Color.Transparent),
                center = Offset(size.width * 0.16f, size.height * 0.16f),
                radius = size.width * 0.72f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x6600B4FF), Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.52f),
                radius = size.width * 0.68f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x55FF6B2C), Color.Transparent),
                center = Offset(size.width * 0.28f, size.height * 0.86f),
                radius = size.width * 0.65f
            )
        )
    }
}

@Composable
private fun NotMiStartPage(
    controller: BrowserController,
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onAddLink: () -> Unit
) {
    val dateLabel = remember {
        SimpleDateFormat("EEE, d MMM", Locale("ru")).format(Date())
            .replaceFirstChar { it.uppercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // ВЕРХНЯЯ ПАНЕЛЬ (вдохновлена Яндекс Браузером, но в стиле notMi + Liquid Glass)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Левый круглый логотип notMi
            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                cornerRadiusOverride = 22.dp,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .size(44.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onOpenMenu() }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "nM",
                        color = Color(0xFF38BDF8),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Центральная пилюля (название + дата)
            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                cornerRadiusOverride = 22.dp,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .height(44.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onOpenSettings() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1A6BFF))
                    )
                    Text(
                        text = "notMi · $dateLabel",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Правая круглая кнопка настроек стекла
            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                cornerRadiusOverride = 22.dp,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .size(44.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onOpenSettings() }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Настройки",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Воздух сверху, чтобы плитки были удобно под большим пальцем (как на скриншоте)
        Spacer(modifier = Modifier.weight(1f))

        // СЕТКА БЫСТРЫХ ССЫЛОК (4 в ряд) + кнопка «Добавить»
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            items(settings.quickLinks) { link ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { controller.loadInput(link.url) }
                ) {
                    LiquidGlassSurface(
                        settings = settings,
                        backdropLayer = backdropLayer,
                        cornerRadiusOverride = 20.dp,
                        tintColor = Color(0xFF141824),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(link.accent.copy(alpha = 0.28f))
                                    .border(1.dp, link.accent.copy(alpha = 0.75f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = link.badge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = link.title,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Плитка "+ Добавить"
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onAddLink() }
                ) {
                    LiquidGlassSurface(
                        settings = settings,
                        backdropLayer = backdropLayer,
                        cornerRadiusOverride = 20.dp,
                        tintColor = Color(0xFF141824),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Добавить",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Добавить",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ГОРИЗОНТАЛЬНЫЙ РЯД БЫСТРЫХ ЧИПОВ НАД ПОИСКОМ
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StartActionChip(
                icon = Icons.Rounded.Tune,
                label = "Стекло: ${settings.preset.label}",
                settings = settings,
                backdropLayer = backdropLayer,
                onClick = onOpenSettings
            )
            StartActionChip(
                icon = Icons.Rounded.Shield,
                label = if (controller.adBlockEnabled) "AdBlock: Вкл" else "AdBlock: Выкл",
                settings = settings,
                backdropLayer = backdropLayer,
                onClick = { controller.adBlockEnabled = !controller.adBlockEnabled }
            )
            StartActionChip(
                icon = Icons.Rounded.DesktopWindows,
                label = if (controller.desktopMode) "ПК версия" else "Моб. версия",
                settings = settings,
                backdropLayer = backdropLayer,
                onClick = { controller.toggleDesktopMode() }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // НИЖНЯЯ ПОИСКОВАЯ КАПСУЛА
        LiquidGlassSurface(
            settings = settings,
            backdropLayer = backdropLayer,
            tintColor = Color(0xFF181D2B),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .iosBouncyClick(
                    springEnabled = settings.springAnimations,
                    hapticsEnabled = settings.hapticsEnabled,
                    pressedScale = 0.97f
                ) { onOpenSearch() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Поиск или адрес сайта",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // НИЖНЯЯ ПАНЕЛЬ ДЕЙСТВИЙ (Новая вкладка, Вкладки, Настройки, Меню)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomIconBtn(Icons.Rounded.Add, "Новая вкладка", settings) {
                controller.createNewTab()
            }
            BottomIconBtn(Icons.Rounded.Tune, "Настройки стекла", settings) {
                onOpenSettings()
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onOpenTabs() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .border(1.7.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = controller.tabs.size.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            BottomIconBtn(Icons.Rounded.MoreVert, "Меню", settings) {
                onOpenMenu()
            }
        }
    }
}

@Composable
private fun StartActionChip(
    icon: ImageVector,
    label: String,
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        settings = settings,
        backdropLayer = backdropLayer,
        cornerRadiusOverride = 18.dp,
        tintColor = Color(0xFF141824),
        modifier = Modifier
            .height(36.dp)
            .iosBouncyClick(
                springEnabled = settings.springAnimations,
                hapticsEnabled = settings.hapticsEnabled
            ) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Text(label, color = Color.White.copy(alpha = 0.90f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun BottomIconBtn(
    icon: ImageVector,
    contentDescription: String,
    settings: BrowserSettingsState,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .iosBouncyClick(
                springEnabled = settings.springAnimations,
                hapticsEnabled = settings.hapticsEnabled
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun GlassSettingsOverlay(
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer?,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14).copy(alpha = 0.92f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Заголовок
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Настройки notMi",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .iosBouncyClick(
                            springEnabled = settings.springAnimations,
                            hapticsEnabled = settings.hapticsEnabled
                        ) { onDismiss() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Готово", color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            // Живой предпросмотр стекла
            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Предпросмотр стекла", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Стиль: ${settings.preset.label} · Размытие ${settings.blurDp.toInt()} dp",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF38BDF8))
                }
            }

            // Пресеты стиля стекла
            Text("Стиль стекла", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPreset.entries.forEach { item ->
                    val selected = settings.preset == item
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFF1A6BFF) else Color.White.copy(alpha = 0.08f))
                            .border(
                                1.dp,
                                if (selected) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(14.dp)
                            )
                            .iosBouncyClick(
                                springEnabled = settings.springAnimations,
                                hapticsEnabled = settings.hapticsEnabled
                            ) { settings.applyPreset(item) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Слайдеры тонкой настройки стекла
            SettingSlider(
                title = "Размытие (Blur)",
                valueLabel = "${settings.blurDp.toInt()} dp",
                value = settings.blurDp,
                range = 4f..32f,
                onValueChange = {
                    settings.blurDp = it
                    settings.save()
                }
            )

            SettingSlider(
                title = "Тонировка / Плотность",
                valueLabel = "${(settings.tintAlpha * 100).toInt()}%",
                value = settings.tintAlpha,
                range = 0.08f..0.65f,
                onValueChange = {
                    settings.tintAlpha = it
                    settings.save()
                }
            )

            SettingSlider(
                title = "Преломление краёв (AGSL)",
                valueLabel = "${settings.refractionDp.toInt()} dp",
                value = settings.refractionDp,
                range = 0f..18f,
                onValueChange = {
                    settings.refractionDp = it
                    settings.save()
                }
            )

            SettingSlider(
                title = "Скругление панелей",
                valueLabel = "${settings.cornerRadiusDp.toInt()} dp",
                value = settings.cornerRadiusDp,
                range = 14f..32f,
                onValueChange = {
                    settings.cornerRadiusDp = it
                    settings.save()
                }
            )

            // Переключатели анимаций и вибрации
            MenuToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Пружинные анимации (iOS)",
                subtitle = "Плавное нажатие, вкладки и панели",
                checked = settings.springAnimations,
                contentColor = Color.White,
                onCheckedChange = {
                    settings.springAnimations = it
                    settings.save()
                }
            )

            MenuToggleRow(
                icon = Icons.Rounded.Tune,
                title = "Тактильный отклик",
                subtitle = "Лёгкая вибрация при нажатиях",
                checked = settings.hapticsEnabled,
                contentColor = Color.White,
                onCheckedChange = {
                    settings.hapticsEnabled = it
                    settings.save()
                }
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun AddQuickLinkDialog(
    onAdd: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить сайт") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название (например, VK)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Адрес (например, vk.com)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (url.isNotBlank()) onAdd(title, url)
                }
            ) {
                Text("Добавить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun GlassAddressOverlay(
    initialUrl: String,
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer?,
    tintColor: Color,
    contentColor: Color,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialUrl,
                selection = TextRange(0, initialUrl.length)
            )
        )
    }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        LiquidGlassSurface(
            settings = settings,
            backdropLayer = backdropLayer,
            tintColor = tintColor,
            tintAlphaMultiplier = 1.25f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(58.dp)
                .clickable(enabled = false) {}
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.72f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { fieldValue = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = contentColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(Color(0xFF38BDF8)),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onSubmit(fieldValue.text) }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (fieldValue.text.isEmpty()) {
                            Text(
                                text = "Введите адрес или запрос...",
                                color = contentColor.copy(alpha = 0.50f),
                                fontSize = 16.sp
                            )
                        }
                        inner()
                    }
                )
                if (fieldValue.text.isNotEmpty()) {
                    IconButton(onClick = { fieldValue = TextFieldValue("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Очистить",
                            tint = contentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTabSwitcherOverlay(
    controller: BrowserController,
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer?,
    onDismiss: () -> Unit
) {
    val contentColor = Color.White
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Вкладки (${controller.tabs.size})",
                color = contentColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 86.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(controller.tabs, key = { it.id }) { tab ->
                    val isSelected = tab.id == controller.activeTabId
                    LiquidGlassSurface(
                        settings = settings,
                        backdropLayer = backdropLayer,
                        tintColor = if (isSelected) Color(0xFF1A3A6B) else Color(0xFF141824),
                        modifier = Modifier
                            .height(140.dp)
                            .iosBouncyClick(
                                springEnabled = settings.springAnimations,
                                hapticsEnabled = settings.hapticsEnabled
                            ) {
                                controller.selectTab(tab.id)
                                onDismiss()
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = tab.title,
                                    color = contentColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { controller.closeTab(tab.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Закрыть вкладку",
                                        tint = contentColor.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = formatHost(tab.url),
                                color = contentColor.copy(alpha = 0.65f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) {
                        controller.createNewTab()
                        onDismiss()
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = contentColor)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Новая вкладка", color = contentColor, fontWeight = FontWeight.Medium)
                }
            }

            LiquidGlassSurface(
                settings = settings,
                backdropLayer = backdropLayer,
                tintColor = Color(0xFF141824),
                modifier = Modifier
                    .height(54.dp)
                    .iosBouncyClick(
                        springEnabled = settings.springAnimations,
                        hapticsEnabled = settings.hapticsEnabled
                    ) { onDismiss() }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Готово", color = contentColor, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MenuActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    settings: BrowserSettingsState,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .iosBouncyClick(
                springEnabled = settings.springAnimations,
                hapticsEnabled = settings.hapticsEnabled
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = tint, fontSize = 12.sp)
    }
}

@Composable
private fun MenuToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    contentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = contentColor.copy(alpha = 0.62f), fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatHost(url: String): String {
    if (url.isBlank()) return "Поиск или адрес"
    return runCatching {
        Uri.parse(url).host?.removePrefix("www.") ?: url
    }.getOrDefault(url)
}
