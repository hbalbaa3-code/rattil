// The Mushaf for Google Play: an asset pack that only the app bundle (rattil.aab) carries; the APK
// on GitHub stays small and downloads in the app. Fast-follow (owner, 8 Dec 2026, build 177): Play
// fetches it by itself straight after the install and patches it with each update. As an
// install-time pack (builds 173-176) it came with the install but Play sent all of it, about
// 114 MB, with every update, though not a byte of it had changed. CI fills it from the pinned
// rattil-data release (ci/fill-mushaf-pack.sh) and checks it file for file against the release and
// the previous build's bundle. data/PlayPack.kt asks Play for it; data/MushafData.kt reads it.
plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("mushaf")
    dynamicDelivery {
        deliveryType.set("fast-follow")
    }
}
