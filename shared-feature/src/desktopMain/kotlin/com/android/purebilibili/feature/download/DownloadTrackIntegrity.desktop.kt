package com.android.purebilibili.feature.download

import com.android.purebilibili.core.platform.DesktopMediaContainerProbe
import java.io.File

actual fun requireReadableDownloadTrack(file: File, kind: DownloadAssetKind) {
    DesktopMediaContainerProbe.requireReadableTrack(file = file, kind = kind)
}
