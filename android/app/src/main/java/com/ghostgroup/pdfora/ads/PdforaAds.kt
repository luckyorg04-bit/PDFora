package com.ghostgroup.pdfora.ads

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.ghostgroup.pdfora.BuildConfig
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class BannerPlacement { HOME, TOOLS, EDITOR, RESULT }

object PdforaAds {
    val canRequestAds = mutableStateOf(false)
    val privacyOptionsRequired = mutableStateOf(false)
    private val initializationStarted = AtomicBoolean(false)
    private const val INTERSTITIAL_PRIMARY = "pdfora-interstitial-primary"
    private const val INTERSTITIAL_SECONDARY = "pdfora-interstitial-secondary"
    private const val REWARDED = "pdfora-rewarded"
    private const val MIN_INTERSTITIAL_INTERVAL_MS = 120_000L
    private const val REWARDED_AD_FREE_MS = 30L * 60L * 1000L
    private const val PREFS = "pdfora_ad_preferences"
    private var lastInterstitialAt = 0L
    private var nextInterstitial = false

    fun requestConsent(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val parameters = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity, parameters,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    updatePrivacyOptionsState(consent)
                    initializeIfAllowed(activity, consent)
                }
            },
            {
                updatePrivacyOptionsState(consent)
                initializeIfAllowed(activity, consent)
            },
        )
    }

    private fun updatePrivacyOptionsState(consent: ConsentInformation) {
        privacyOptionsRequired.value =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            val consent = UserMessagingPlatform.getConsentInformation(activity)
            updatePrivacyOptionsState(consent)
            initializeIfAllowed(activity, consent)
        }
    }

    private fun initializeIfAllowed(activity: Activity, consent: ConsentInformation) {
        if (!consent.canRequestAds() || !initializationStarted.compareAndSet(false, true)) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            MobileAds.initialize(
                activity.applicationContext,
                InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build(),
            ) {
                canRequestAds.value = true
                startPreloading()
            }
        }
    }

    private fun startPreloading() {
        val primary = AdRequest.Builder(BuildConfig.ADMOB_INTERSTITIAL_ID).build()
        val secondary = AdRequest.Builder(BuildConfig.ADMOB_INTERSTITIAL_2_ID).build()
        val rewarded = AdRequest.Builder(BuildConfig.ADMOB_REWARDED_ID).build()
        InterstitialAdPreloader.start(INTERSTITIAL_PRIMARY, PreloadConfiguration(primary, 2))
        InterstitialAdPreloader.start(INTERSTITIAL_SECONDARY, PreloadConfiguration(secondary, 2))
        RewardedAdPreloader.start(REWARDED, PreloadConfiguration(rewarded, 2))
    }

    /** Called only after a successful user-initiated save/export. Never blocks the save. */
    fun showPostSaveInterstitial(activity: Activity) {
        if (!canRequestAds.value || activity.isFinishing || activity.isDestroyed) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialAt < MIN_INTERSTITIAL_INTERVAL_MS) return
        if (activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("ad_free_until", 0L) > now) return

        val first = if (nextInterstitial) INTERSTITIAL_SECONDARY else INTERSTITIAL_PRIMARY
        val second = if (nextInterstitial) INTERSTITIAL_PRIMARY else INTERSTITIAL_SECONDARY
        val ad = InterstitialAdPreloader.pollAd(first) ?: InterstitialAdPreloader.pollAd(second) ?: return
        nextInterstitial = !nextInterstitial
        lastInterstitialAt = now
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() = Unit
            override fun onAdDismissedFullScreenContent() = Unit
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError) = Unit
            override fun onAdImpression() = Unit
            override fun onAdClicked() = Unit
        }
        ad.show(activity)
    }

    /** User-initiated reward: 30 minutes without interstitials after Google confirms the reward. */
    fun showRewarded(activity: Activity) {
        if (!canRequestAds.value || activity.isFinishing || activity.isDestroyed) {
            Toast.makeText(activity, "Ad is not ready yet. Try again shortly.", Toast.LENGTH_SHORT).show()
            return
        }
        val ad = RewardedAdPreloader.pollAd(REWARDED)
        if (ad == null) {
            Toast.makeText(activity, "Rewarded ad is loading. Try again shortly.", Toast.LENGTH_SHORT).show()
            return
        }
        var earned = false
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdShowedFullScreenContent() = Unit
            override fun onAdDismissedFullScreenContent() = Unit
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError) = Unit
            override fun onAdImpression() = Unit
            override fun onAdClicked() = Unit
        }
        ad.show(activity) {
            earned = true
            val until = System.currentTimeMillis() + REWARDED_AD_FREE_MS
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong("ad_free_until", until).apply()
            Toast.makeText(activity, "Reward earned: 30 minutes without interstitial ads.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun PdforaBannerAd(placement: BannerPlacement = BannerPlacement.HOME) {
    val context = LocalContext.current
    val canRequestAds by PdforaAds.canRequestAds
    if (!canRequestAds) return

    val adUnitId = when (placement) {
        BannerPlacement.HOME -> BuildConfig.ADMOB_HOME_BANNER_ID
        BannerPlacement.TOOLS -> BuildConfig.ADMOB_TOOLS_BANNER_ID
        BannerPlacement.EDITOR -> BuildConfig.ADMOB_EDITOR_BANNER_ID
        BannerPlacement.RESULT -> BuildConfig.ADMOB_RESULT_BANNER_ID
    }
    val adView = remember(context) { AdView(context) }
    val widthDp = remember(context) {
        (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt()
    }
    val adSize = remember(widthDp) { AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp) }

    AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth().wrapContentHeight())

    LaunchedEffect(adView, adSize) {
        val request = BannerAdRequest.Builder(adUnitId, adSize).build()
        adView.loadAd(request, object : AdLoadCallback<BannerAd> {
            override fun onAdLoaded(ad: BannerAd) = Unit
            override fun onAdFailedToLoad(adError: LoadAdError) = Unit
        })
    }

    DisposableEffect(adView) { onDispose { adView.destroy() } }
}
