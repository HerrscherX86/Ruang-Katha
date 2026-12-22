package id.my.f1zz.ruangkatha.core.ui.glass

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.PrismalGlassPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device proof of the glass baseline (PRD §4, §8 Phase 0).
 *
 * `minSdk` is 33 specifically to guarantee PrismalAGSL's **Liquid** tier — full AGSL
 * refraction — on every supported device, so that no legacy/standard fallback path has to be
 * built or tested. A green build is *not* evidence of that: the tier is resolved at runtime
 * (`PrismalGlass.pipeline` delegates to `isAGSLShaderSupported()`, i.e.
 * `Build.VERSION.SDK_INT >= 33`), so it can only be observed on real hardware.
 *
 * This test pins the assumption the whole design system rests on. If `minSdk` is ever
 * lowered, or a future Prismal release gates the Liquid tier on something other than the SDK
 * level, it fails loudly instead of the app silently shipping frosted-glass degradation.
 *
 * Lives in `:core:ui` because that is the only module permitted to reference PrismalAGSL —
 * every other module sees just the wrappers ([GlassSurface], [GlassTopBar]).
 *
 * Run with `./gradlew :core:ui:connectedDebugAndroidTest` on a connected API 33+ device.
 */
@RunWith(AndroidJUnit4::class)
class PrismalGlassTierTest {

    @Test
    fun prismalIsSupportedOnThisDevice() {
        assertTrue(
            "PrismalAGSL reports itself unsupported on API ${Build.VERSION.SDK_INT}.",
            PrismalGlass.isSupported(),
        )
    }

    @Test
    fun deviceMeetsTheGlassBaselineApiLevel() {
        // Structurally implied by `minSdk = 33`, so this can only fail if the test APK was
        // somehow installed on a device the glass baseline does not cover. Worth failing
        // explicitly, because every other assertion here would then be meaningless.
        assertTrue(
            "The glass baseline requires API 33+ (minSdk); device reports API ${Build.VERSION.SDK_INT}.",
            Build.VERSION.SDK_INT >= 33,
        )
    }

    @Test
    fun glassPipelineResolvesToTheLiquidTier() {
        assertEquals(
            "Expected Prismal's Liquid tier on API ${Build.VERSION.SDK_INT}, " +
                "but PrismalGlass.pipeline resolved to ${PrismalGlass.pipeline}.",
            PrismalGlassPipeline.Liquid,
            PrismalGlass.pipeline,
        )
    }

    @Test
    fun liquidTierExposesRefractionAndAgslEffects() {
        assertTrue(
            "Backdrop blur requires API 31+; GlassDefaults tuning assumes it is available.",
            PrismalGlass.supportsBackdropBlur,
        )
        assertTrue(
            "GlassSurface sets refractionHeight/refractionAmount, so refraction must be available.",
            PrismalGlass.supportsRefraction,
        )
        assertTrue(
            "The design system has no non-AGSL fallback path, so AGSL effects must be available.",
            PrismalGlass.supportsAgslEffects,
        )
    }
}
