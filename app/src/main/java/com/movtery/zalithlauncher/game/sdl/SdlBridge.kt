package com.movtery.zalithlauncher.game.sdl

import androidx.annotation.Keep

@Keep
object SdlBridge {
    @Keep
    @JvmStatic
    external fun initializeControllerSubsystems()

    @Keep
    @JvmStatic
    external fun isSdlRenderActive(): Boolean

    @Keep
    @JvmStatic
    external fun setNativeTextInputActive(active: Boolean): Boolean
}
