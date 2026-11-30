package app.frequencia.tracker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.frequencia.tracker.ui.theme.LocalCatColors

/** O que o gatinho está fazendo. */
enum class CatMood {
    /** Olhos abertos, pisca de vez em quando, rabo balançando. */
    AWAKE,

    /** Olhos fechados em arco para cima e bochechas mais fortes. */
    HAPPY,

    /** Dormindo: respiração lenta, rabo parado. */
    ASLEEP,
}

/**
 * Gatinho desenhado à mão em Canvas.
 *
 * Desenhado em vez de importado de um arquivo por três motivos que se somam: as cores saem do tema,
 * então ele acompanha claro e escuro sem uma segunda cópia; as partes são animáveis
 * independentemente, o que um vetor estático não permite; e não entra biblioteca nenhuma no
 * aplicativo — nada de Lottie e do JSON que ele carregaria em tempo de execução.
 *
 * Toda a geometria vive numa caixa de 100x100 e é escalada no fim. Isso mantém os números legíveis
 * e faz o mesmo desenho servir de 48dp a 160dp sem ajuste.
 */
@Composable
fun CatMascot(
    mood: CatMood,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp,
) {
    val palette = LocalCatColors.current
    val transition = rememberInfiniteTransition(label = "cat")

    // Respiração: o corpo estica devagar no eixo vertical. É o que separa um desenho de um bicho.
    val breathe by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (mood == CatMood.ASLEEP) 1.035f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (mood == CatMood.ASLEEP) 3200 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )

    val tailSway by transition.animateFloat(
        initialValue = -9f,
        targetValue = 9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tail",
    )

    // Piscada: quase todo o ciclo com o olho aberto, um instante fechado. Um seno faria o gato
    // parecer sonolento o tempo inteiro.
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 4200
                1f at 0
                1f at 3800
                0.1f at 3920
                0.1f at 4000
                1f at 4120
            },
        ),
        label = "blink",
    )

    // Entrada com mola: o gatinho chega quicando quando a tela passa a mostrá-lo.
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val entry by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "entry",
    )

    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 100f
        scale(scale = entry, pivot = center) {
            scale(scaleX = 1f, scaleY = breathe, pivot = Offset(center.x, this.size.height)) {
                drawCat(
                    unit = unit,
                    palette = palette,
                    mood = mood,
                    tailAngle = if (mood == CatMood.ASLEEP) -4f else tailSway,
                    eyeOpen = if (mood == CatMood.AWAKE) blink else 0f,
                )
            }
        }
    }
}

/** Cores do gatinho, vindas do tema. */
data class CatColors(
    val fur: Color,
    val furShade: Color,
    val ink: Color,
    val blush: Color,
)

private fun DrawScope.drawCat(
    unit: Float,
    palette: CatColors,
    mood: CatMood,
    tailAngle: Float,
    eyeOpen: Float,
) {
    fun x(v: Float) = v * unit
    fun p(vx: Float, vy: Float) = Offset(vx * unit, vy * unit)

    // --- Rabo, atrás do corpo ---
    rotate(degrees = tailAngle, pivot = p(70f, 90f)) {
        val tail = Path().apply {
            moveTo(x(68f), x(91f))
            cubicTo(x(90f), x(94f), x(99f), x(78f), x(90f), x(64f))
        }
        drawPath(
            path = tail,
            color = palette.furShade,
            style = Stroke(width = x(9f), cap = StrokeCap.Round),
        )
    }

    // --- Corpo sentado ---
    val body = Path().apply {
        moveTo(x(31f), x(96f))
        cubicTo(x(24f), x(84f), x(25f), x(64f), x(35f), x(55f))
        cubicTo(x(43f), x(48f), x(57f), x(48f), x(65f), x(55f))
        cubicTo(x(75f), x(64f), x(76f), x(84f), x(69f), x(96f))
        cubicTo(x(57f), x(99.5f), x(43f), x(99.5f), x(31f), x(96f))
        close()
    }
    drawPath(body, palette.fur)

    // Patinhas da frente
    drawOval(
        color = palette.furShade,
        topLeft = p(33f, 89f),
        size = Size(x(17f), x(10f)),
    )
    drawOval(
        color = palette.furShade,
        topLeft = p(50f, 89f),
        size = Size(x(17f), x(10f)),
    )

    // --- Orelhas, antes da cabeça para o encaixe ficar limpo ---
    val leftEar = Path().apply {
        moveTo(x(26f), x(30f))
        cubicTo(x(24f), x(13f), x(27f), x(6f), x(32f), x(8f))
        cubicTo(x(38f), x(11f), x(45f), x(16f), x(49f), x(22f))
        close()
    }
    val rightEar = Path().apply {
        moveTo(x(74f), x(30f))
        cubicTo(x(76f), x(13f), x(73f), x(6f), x(68f), x(8f))
        cubicTo(x(62f), x(11f), x(55f), x(16f), x(51f), x(22f))
        close()
    }
    drawPath(leftEar, palette.fur)
    drawPath(rightEar, palette.fur)

    val leftInner = Path().apply {
        moveTo(x(30f), x(26f))
        cubicTo(x(29f), x(16f), x(30.5f), x(12f), x(33.5f), x(13.5f))
        cubicTo(x(37f), x(15.5f), x(41f), x(19f), x(43.5f), x(22.5f))
        close()
    }
    val rightInner = Path().apply {
        moveTo(x(70f), x(26f))
        cubicTo(x(71f), x(16f), x(69.5f), x(12f), x(66.5f), x(13.5f))
        cubicTo(x(63f), x(15.5f), x(59f), x(19f), x(56.5f), x(22.5f))
        close()
    }
    drawPath(leftInner, palette.blush)
    drawPath(rightInner, palette.blush)

    // --- Cabeça ---
    drawOval(
        color = palette.fur,
        topLeft = p(21f, 17f),
        size = Size(x(58f), x(50f)),
    )

    // Bochechas
    val blushAlpha = if (mood == CatMood.HAPPY) 1f else 0.65f
    drawOval(
        color = palette.blush.copy(alpha = blushAlpha),
        topLeft = p(26f, 45f),
        size = Size(x(13f), x(8f)),
    )
    drawOval(
        color = palette.blush.copy(alpha = blushAlpha),
        topLeft = p(61f, 45f),
        size = Size(x(13f), x(8f)),
    )

    // --- Olhos ---
    val eyeStroke = Stroke(width = x(3.2f), cap = StrokeCap.Round)
    listOf(36f, 64f).forEach { cx ->
        if (eyeOpen > 0.35f) {
            // Aberto: a pupila achata na piscada em vez de sumir de repente.
            drawOval(
                color = palette.ink,
                topLeft = p(cx - 3.6f, 38f - 4.6f * eyeOpen + 4.6f),
                size = Size(x(7.2f), x(9.2f) * eyeOpen),
            )
        } else {
            // Fechado, arco para cima: lê como contente, não como triste.
            drawArc(
                color = palette.ink,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = p(cx - 5f, 36f),
                size = Size(x(10f), x(9f)),
                style = eyeStroke,
            )
        }
    }

    // --- Focinho ---
    val nose = Path().apply {
        moveTo(x(50f), x(52.5f))
        cubicTo(x(47f), x(52.5f), x(46f), x(49.5f), x(48f), x(48.8f))
        cubicTo(x(49f), x(48.4f), x(49.6f), x(48.9f), x(50f), x(49.6f))
        cubicTo(x(50.4f), x(48.9f), x(51f), x(48.4f), x(52f), x(48.8f))
        cubicTo(x(54f), x(49.5f), x(53f), x(52.5f), x(50f), x(52.5f))
        close()
    }
    drawPath(nose, palette.ink)

    // Boca: dois arcos curtos formando o ω clássico
    val mouth = Stroke(width = x(2.2f), cap = StrokeCap.Round)
    drawArc(
        color = palette.ink,
        startAngle = 0f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = p(44f, 52f),
        size = Size(x(6f), x(5f)),
        style = mouth,
    )
    drawArc(
        color = palette.ink,
        startAngle = 50f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = p(50f, 52f),
        size = Size(x(6f), x(5f)),
        style = mouth,
    )

    // --- Zs de quem está dormindo ---
    if (mood == CatMood.ASLEEP) {
        translate(left = x(6f), top = -x(4f)) {
            val z = Stroke(width = x(2f), cap = StrokeCap.Round)
            listOf(Triple(78f, 22f, 5f), Triple(86f, 12f, 3.6f)).forEach { (zx, zy, s) ->
                val path = Path().apply {
                    moveTo(x(zx), x(zy))
                    lineTo(x(zx + s), x(zy))
                    lineTo(x(zx), x(zy + s))
                    lineTo(x(zx + s), x(zy + s))
                }
                drawPath(path, palette.ink.copy(alpha = 0.55f), style = z)
            }
        }
    }
}
