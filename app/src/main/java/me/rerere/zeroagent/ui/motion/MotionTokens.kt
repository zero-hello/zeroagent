package me.rerere.zeroagent.ui.motion

import androidx.compose.animation.core.*
import me.rerere.zeroagent.ui.designsystem.ZeroMotion

/** 動畫集中設定：微互動保留彈性，頁面有較清楚的進出過程。 */
object MotionTokens {
    const val PressScale = .98f // 按下縮放比例
    const val Damping = .82f // 空間彈簧阻尼
    const val Stiffness = 180f // 剛性，越小越舒緩
    const val ImageFadeMillis = 200 // 含記憶體快取命中的純透明度淡入
    const val PageFadeMillis = 320
    const val RouteTravelMillis = 300
    const val RouteParallaxFraction = .28f
    const val RouteBackPageOpacity = .65f
    const val RoutePredictiveBackScale = .96f
    const val ContentChangeAlpha = .76f // 明確展開／模式切換的淡入起點
    const val BackgroundFrameMillis = 33L // 上限約 30fps；背景暫停
    fun <T> spatial(): FiniteAnimationSpec<T> = ZeroMotion.fluid()
    fun <T> effects(): FiniteAnimationSpec<T> = ZeroMotion.snappy()
}
