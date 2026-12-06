package com.android.purebilibili.core.theme

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.plugin.skin.InstalledUiSkinPackage
import com.android.purebilibili.core.plugin.skin.SkinCatalogLoader
import com.android.purebilibili.core.plugin.skin.UiSkinAssets
import com.android.purebilibili.core.plugin.skin.UiSkinColorTokens
import com.android.purebilibili.core.plugin.skin.UiSkinManifest
import com.android.purebilibili.core.plugin.skin.UiSkinState
import com.android.purebilibili.core.plugin.skin.UiSkinSurface
import com.android.purebilibili.core.plugin.skin.extractLottieDominantAccentColor
import com.android.purebilibili.core.plugin.skin.resolveDesktopLottieSiblingImage
import com.android.purebilibili.core.plugin.skin.resolveExtendedSurfaceInfo
import com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.HomeUiSkinDecoration
import com.android.purebilibili.feature.home.components.resolveSideBarSkinVisuals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Path

class DesktopThemeAtmosphereAndSkinTest {

    @Test
    fun `resolveThemeAtmosphereSpec harmonizes near-neutral skin tint and surfaces artwork`() {
        val pkg = InstalledUiSkinPackage(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = "skin-demo",
                displayName = "星海茶话会",
                version = "1.0.0",
                apiVersion = 1,
                surfaces = setOf(UiSkinSurface.HOME_TOP_CHROME, UiSkinSurface.PROFILE),
                assets = UiSkinAssets(
                    topAtmosphere = "assets/head_bg.png",
                    homeProfileBackground = "assets/head_myself_bg.png",
                ),
                colors = UiSkinColorTokens(
                    topAtmosphereTint = "#F5F5F5", // near-neutral white-gray tint
                    bottomBarTrimTint = "#6E56CF",
                ),
            ),
            packageSha256 = "0123456789abcdef0123456789abcdef",
            packagePath = "C:/tmp/skin-demo.bpskin",
            installedAtMillis = 1L,
            enabled = true,
            assetFiles = mapOf(
                "assets/head_bg.png" to "C:/tmp/head_bg.png",
                "assets/head_myself_bg.png" to "C:/tmp/head_myself_bg.png",
            ),
        )
        val primary = Color(0xFFFB7299)
        val tertiary = Color(0xFF00A1D6)

        val spec = resolveThemeAtmosphereSpec(
            uiSkinState = UiSkinState(enabled = true, activeSkin = pkg),
            primaryColor = primary,
            tertiaryColor = tertiary,
            surfaceColor = Color.White,
            backgroundColor = Color(0xFFFAFAFA),
            isDark = false,
            isAmoled = false,
            hasGlobalWallpaper = false,
        )

        assertTrue(spec.hasActiveSkin)
        assertEquals("skin-demo", spec.activeSkinId)
        assertEquals("星海茶话会", spec.activeSkinName)
        assertEquals("C:/tmp/head_bg.png", spec.topAtmosphereImagePath)
        assertTrue(spec.topAtmosphereAlpha > 0f)
        // Near-neutral #F5F5F5 gets pulled toward theme primary instead of staying flat gray
        assertNotEquals(Color(0xFFF5F5F5), spec.primaryGlow)
        assertEquals(Color(0xFF6E56CF), spec.secondaryGlow)
    }

    @Test
    fun `resolveThemeAtmosphereSpec scales down intensity on AMOLED and global wallpaper`() {
        val darkNormal = resolveThemeAtmosphereSpec(
            uiSkinState = UiSkinState(enabled = false),
            primaryColor = Color(0xFFFB7299),
            tertiaryColor = Color(0xFF00A1D6),
            surfaceColor = Color(0xFF18181C),
            backgroundColor = Color(0xFF121216),
            isDark = true,
            isAmoled = false,
            hasGlobalWallpaper = false,
        )
        val darkAmoled = resolveThemeAtmosphereSpec(
            uiSkinState = UiSkinState(enabled = false),
            primaryColor = Color(0xFFFB7299),
            tertiaryColor = Color(0xFF00A1D6),
            surfaceColor = Color.Black,
            backgroundColor = Color.Black,
            isDark = true,
            isAmoled = true,
            hasGlobalWallpaper = false,
        )
        val withWallpaper = resolveThemeAtmosphereSpec(
            uiSkinState = UiSkinState(enabled = false),
            primaryColor = Color(0xFFFB7299),
            tertiaryColor = Color(0xFF00A1D6),
            surfaceColor = Color.White,
            backgroundColor = Color(0xFFFAFAFA),
            isDark = false,
            isAmoled = false,
            hasGlobalWallpaper = true,
        )

        assertFalse(darkNormal.hasActiveSkin)
        assertTrue(darkAmoled.primaryAlpha < darkNormal.primaryAlpha)
        assertTrue(withWallpaper.primaryAlpha < darkNormal.primaryAlpha)
    }

    @Test
    fun `resolveExtendedSurfaceInfo and resolveSideBarSkinVisuals expose desktop skin layers`() {
        val pkg = InstalledUiSkinPackage(
            manifest = UiSkinManifest(
                formatVersion = 1,
                skinId = "skin-sakura",
                displayName = "樱花漫步",
                version = "2.0.0",
                apiVersion = 1,
                surfaces = setOf(
                    UiSkinSurface.HOME_BOTTOM_BAR,
                    UiSkinSurface.HOME_DRAWER,
                    UiSkinSurface.COMMENT_CARD,
                ),
                assets = UiSkinAssets(
                    coverImage = "assets/cover_image.png",
                    commentCardBgImage = "assets/comment_card_bg.png",
                    fanCardImage = "assets/fan_card.png",
                ),
                colors = UiSkinColorTokens(
                    bottomBarSelectedTint = "#E91E63",
                    sideBackgroundTint = "#FCE4EC",
                ),
            ),
            packageSha256 = "abcdef0123456789abcdef0123456789",
            packagePath = "C:/tmp/sakura.bpskin",
            installedAtMillis = 2L,
            enabled = true,
            assetFiles = mapOf(
                "assets/cover_image.png" to "C:/tmp/cover.png",
                "assets/comment_card_bg.png" to "C:/tmp/comment.png",
                "assets/fan_card.png" to "C:/tmp/fan.png",
            ),
        )

        val extended = UiSkinState(enabled = true, activeSkin = pkg)
            .resolveExtendedSurfaceInfo(fallbackAccent = Color.Cyan)
        assertNotNull(extended)
        assertEquals(Color(0xFFE91E63), extended!!.accentColor)
        assertEquals(Color(0xFFFCE4EC), extended.secondaryColor)
        assertEquals("C:/tmp/cover.png", extended.coverImagePath)
        assertEquals("C:/tmp/comment.png", extended.commentCardBgPath)
        assertEquals("C:/tmp/fan.png", extended.fanCardImagePath)

        val sidebarVisuals = resolveSideBarSkinVisuals(
            bottomBarDecoration = BottomBarUiSkinDecoration(
                skinId = "skin-sakura",
                bottomTrimTint = Color(0xFFF8BBD0),
                bottomTrimAccent = Color(0xFFE91E63),
                bottomSelectedTint = Color(0xFFE91E63),
                bottomTrimImagePath = "C:/tmp/tail_bg.png",
            ),
            homeDecoration = HomeUiSkinDecoration(
                skinId = "skin-sakura",
                topAtmosphereTint = Color(0xFFF48FB1),
                searchCapsuleTint = Color.White,
                sideBackgroundImagePath = "C:/tmp/side_bg.png",
                sideBottomTrimImagePath = "C:/tmp/side_bg_bottom.png",
                sideBackgroundTint = Color(0xFFFCE4EC),
            ),
        )
        assertTrue(sidebarVisuals.hasSkinOverlay)
        assertEquals("C:/tmp/side_bg.png", sidebarVisuals.backgroundImagePath)
        assertEquals("C:/tmp/side_bg_bottom.png", sidebarVisuals.bottomTrimImagePath)
        assertEquals(Color(0xFFFCE4EC), sidebarVisuals.tintColor)
        assertEquals(Color(0xFFE91E63), sidebarVisuals.selectedAccentColor)
    }

    @Test
    fun `Windows 10 registry parsers and image sampler extract expected colors`() {
        val abgrRegOutput = """
            HKEY_CURRENT_USER\Software\Microsoft\Windows\DWM
                AccentColor    REG_DWORD    0xff9972fb
        """.trimIndent()
        val parsedAbgr = parseWindowsRegistryAbgrColor(abgrRegOutput, "AccentColor")
        assertNotNull(parsedAbgr)
        assertEquals(Color(red = 0xFB, green = 0x72, blue = 0x99, alpha = 0xFF), parsedAbgr)

        val argbRegOutput = """
            HKEY_CURRENT_USER\Software\Microsoft\Windows\DWM
                ColorizationColor    REG_DWORD    0xc400a1d6
        """.trimIndent()
        val parsedArgb = parseWindowsRegistryArgbColor(argbRegOutput, "ColorizationColor")
        assertNotNull(parsedArgb)
        assertEquals(Color(red = 0x00, green = 0xA1, blue = 0xD6, alpha = 0xFF), parsedArgb)

        val wallpaperOutput = """
            HKEY_CURRENT_USER\Control Panel\Desktop
                WallPaper    REG_SZ    E:\Wallpapers\bili_sky.png
        """.trimIndent()
        assertEquals(
            "E:\\Wallpapers\\bili_sky.png",
            parseWindowsRegistryStringValue(wallpaperOutput, "WallPaper"),
        )

        val image = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).apply {
            for (y in 0 until 32) {
                for (x in 0 until 32) {
                    setRGB(x, y, 0xFF2288EE.toInt())
                }
            }
        }
        val sampled = sampleDominantColorFromBufferedImage(image)
        assertEquals(Color(red = 0x22, green = 0x88, blue = 0xEE, alpha = 0xFF), sampled)
    }

    @Test
    fun `desktop Lottie fallback locates sibling preview artwork or extracts JSON accent`(@TempDir tempDir: Path) {
        val assetsDir = tempDir.toFile()
        val jsonFile = File(assetsDir, "progress_icon.json").apply {
            writeText(
                """{"v":"5.7.4","layers":[{"shapes":[{"ty":"fl","c":{"a":0,"k":[0.98,0.45,0.60,1]}}]}]}""",
                Charsets.UTF_8,
            )
        }

        // Before creating sibling PNG, should extract accent from Lottie JSON
        assertNull(resolveDesktopLottieSiblingImage(jsonFile.absolutePath))
        val accent = extractLottieDominantAccentColor(jsonFile.absolutePath)
        assertNotNull(accent)
        assertTrue(accent!!.red > 0.9f)
        assertTrue(accent.green in 0.4f..0.5f)

        // Once sibling static artwork exists, resolveDesktopLottieSiblingImage prefers it
        val siblingPng = File(assetsDir, "progress_static_icon.png").apply {
            writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        }
        val resolvedSibling = resolveDesktopLottieSiblingImage(jsonFile.absolutePath)
        assertEquals(siblingPng.absolutePath, resolvedSibling?.absolutePath)
    }

    @Test
    fun `bundled SkinCatalog loads non-empty themes on desktop JVM`() {
        val catalog = SkinCatalogLoader.loadOrDefault(PlatformContext.Default)
        assertTrue(catalog.themes.isNotEmpty(), "Expected bundled rovniced-skin-catalog.json to load on desktop")
    }
}
