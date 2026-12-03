package com.ghostgroup.pdfora.ads

import android.app.Activity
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
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * PDFora ships Google's official test IDs until its publisher account is connected.
 * Replace both IDs with the values created for PDFora in AdMob before production release.
 */
object PdforaAds {
    const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val HOME_BANNER_ID = "/21775744923/example/adaptive-banner"

    val canRequestAds = mutableStateOf(false)
    val privacyOptionsRequired = mutableStateOf(false)
    private val initializationStarted = AtomicBoolean(false)

    /** Refresh consent at app launch, show any configured privacy form, then initialize ads. */
    fun requestConsent(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val parameters = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity,
            parameters,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    updatePrivacyOptionsState(consent)
                    initializeIfAllowed(activity, consent)
                }
            },
            {
                // A prior valid consent may still allow ads when the update request is offline.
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
                InitializationConfig.Builder(APP_ID).build(),
            ) {
                canRequestAds.value = true
            }
        }
    }
}

@Composable
fun PdforaBannerAd() {
    val context = LocalContext.current
    val canRequestAds by PdforaAds.canRequestAds
    if (!canRequestAds) return

    val adView = remember(context) { AdView(context) }
    val widthDp = remember(context) {
        (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt()
    }
    val adSize = remember(widthDp) { AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp) }

    AndroidView(
        factory = { adView },
        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
    )

    LaunchedEffect(adView, adSize) {
        val request = BannerAdRequest.Builder(PdforaAds.HOME_BANNER_ID, adSize).build()
        adView.loadAd(
            request,
            object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) = Unit
                override fun onAdFailedToLoad(adError: LoadAdError) = Unit
            },
        )
    }

    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }
}
