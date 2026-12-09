// The Mushaf for Google Play (owner, 7 Dec 2026): an install-time asset pack, so a Play install
// comes with all 604 pages and opens straight to reading, with nothing to download. Only the app
// bundle (rattil.aab) carries it; the APK on GitHub stays small and downloads in the app (an APK
// installed by hand always downloads whole). CI fills it from the pinned rattil-data release
// (ci/fill-mushaf-pack.sh), its files stored uncompressed (androidResources.noCompress in :app),
// and checks it file for file against the release and the previous build's bundle, so Play can
// send updates without it. data/MushafData.kt reads it from the app's assets.
plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("mushaf")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}
