// The Mushaf for Google Play: an install-time asset pack, so a Play install comes with all
// 604 pages and opens straight to reading. Only the app bundle (rattil.aab) carries it; the
// APK on GitHub stays small and downloads the Mushaf in the app. CI fills it from the
// rattil-data release (ci/fill-mushaf-pack.sh); data/MushafData.kt reads it from the assets.
plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("mushaf")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}
