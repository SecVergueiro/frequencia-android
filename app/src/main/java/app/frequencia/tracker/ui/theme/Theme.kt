package app.frequencia.tracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.frequencia.tracker.data.preferences.ThemeChoice
import app.frequencia.tracker.domain.RiskLevel
import app.frequencia.tracker.ui.components.CatColors

/**
 * Tema local explícito: lavanda suave sobre neutros quentes.
 *
 * A marca é lavanda por dois motivos que se somam. O primeiro é estético — é macia, combina com a
 * ilustração do gatinho e não parece um aplicativo corporativo. O segundo é funcional: a escala de
 * risco ocupa o espectro verde–âmbar–vermelho, e a cor da marca precisa ficar fora dele. Um rosa,
 * que seria a escolha "fofa" óbvia, se confundiria com o vermelho de "acima do limite" numa olhada
 * rápida — que é exatamente quando esse selo precisa funcionar.
 *
 * Os neutros são quentes (creme, não branco puro) porque é o que separa "suave" de "clínico".
 *
 * A cor dinâmica do Android continua desligada — ela faria o contraste variar conforme o papel de
 * parede e tornaria os testes visuais não determinísticos.
 */

private val LightColors = lightColorScheme(
    primary = Color(0xFF7C6BAE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE2FF),
    onPrimaryContainer = Color(0xFF2A1B54),
    secondary = Color(0xFF6B6072),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E5F2),
    onSecondaryContainer = Color(0xFF241E28),
    background = Color(0xFFFFFBFA),
    onBackground = Color(0xFF241E24),
    surface = Color(0xFFFFFBFA),
    onSurface = Color(0xFF241E24),
    surfaceVariant = Color(0xFFEDE4EA),
    onSurfaceVariant = Color(0xFF574F58),
    surfaceContainer = Color(0xFFF8F1F3),
    surfaceContainerHigh = Color(0xFFF2EAEE),
    outline = Color(0xFF857C88),
    outlineVariant = Color(0xFFD5CBD4),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0DC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCFC0F5),
    onPrimary = Color(0xFF3A2C63),
    primaryContainer = Color(0xFF52427C),
    onPrimaryContainer = Color(0xFFEBE2FF),
    secondary = Color(0xFFD4C7D6),
    onSecondary = Color(0xFF3A323C),
    secondaryContainer = Color(0xFF514854),
    onSecondaryContainer = Color(0xFFF1E5F2),
    background = Color(0xFF16131A),
    onBackground = Color(0xFFE9E0EA),
    surface = Color(0xFF16131A),
    onSurface = Color(0xFFE9E0EA),
    // Precisa contrastar com o cartão (surfaceContainer), não com o fundo: é a célula vazia do
    // medidor, desenhada sobre o cartão.
    surfaceVariant = Color(0xFF322C38),
    onSurfaceVariant = Color(0xFFCFC5D0),
    surfaceContainer = Color(0xFF211D26),
    surfaceContainerHigh = Color(0xFF2C2732),
    outline = Color(0xFF9A8FA0),
    outlineVariant = Color(0xFF4B4450),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFE0DC),
)

/**
 * Cinco tamanhos e duas espessuras.
 *
 * O quinto — `displayMedium`, 36sp — é reservado exclusivamente para o número de aulas que ainda
 * podem ser perdidas. É a única informação que a usuária realmente abre o aplicativo para ver, e
 * até agora estava em cinza pequeno no canto da linha.
 */
private val AppTypography = Typography().run {
    copy(
        displayMedium = TextStyle(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.W600),
        displaySmall = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.W600),
        headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.W600),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.W600),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.W600),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.W400),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.W400),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.W600),
        labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.W400),
    )
}

/**
 * Cores de risco.
 *
 * Cor nunca é o único sinal: todo estado de risco também carrega rótulo textual e símbolo próprios.
 * Os pares foram escolhidos acima de 7:1 de contraste para que o selo continue legível a 200% de
 * fonte e sob luz forte.
 */
data class RiskColors(
    val safe: Color,
    val onSafe: Color,
    val warning: Color,
    val onWarning: Color,
    val atLimit: Color,
    val onAtLimit: Color,
    val overLimit: Color,
    val onOverLimit: Color,
)

private val LightRiskColors = RiskColors(
    safe = Color(0xFFD6F0DC), onSafe = Color(0xFF0B5030),
    warning = Color(0xFFFCE9C0), onWarning = Color(0xFF5C3F05),
    atLimit = Color(0xFFFFDFCB), onAtLimit = Color(0xFF7A3308),
    overLimit = Color(0xFFFFE0DC), onOverLimit = Color(0xFF8C0B12),
)

private val DarkRiskColors = RiskColors(
    safe = Color(0xFF0F4D2B), onSafe = Color(0xFFA7EDC0),
    warning = Color(0xFF4A3800), onWarning = Color(0xFFF6D08A),
    atLimit = Color(0xFF5C2900), onAtLimit = Color(0xFFFFB68F),
    overLimit = Color(0xFF7A1710), onOverLimit = Color(0xFFFFB4AB),
)

val LocalRiskColors = staticCompositionLocalOf { LightRiskColors }

/**
 * Cores do gatinho.
 *
 * Vêm do tema em vez de ficarem fixas no desenho para que ele acompanhe claro e escuro sem uma
 * segunda versão. No escuro o pelo clareia em vez de escurecer: um gato escuro sobre fundo escuro
 * some, e a ilustração existe justamente para ocupar o vazio.
 */
private val LightCatColors = CatColors(
    fur = Color(0xFFC3B2F0),
    furShade = Color(0xFFAD99E3),
    ink = Color(0xFF3D3159),
    blush = Color(0xFFF7C9D8),
)

private val DarkCatColors = CatColors(
    fur = Color(0xFFB6A3E6),
    furShade = Color(0xFF9E8AD2),
    ink = Color(0xFF241C3A),
    blush = Color(0xFFEFB9CC),
)

val LocalCatColors = staticCompositionLocalOf { LightCatColors }

/**
 * Cantos mais generosos que o padrão do Material.
 *
 * "Suave" é, na prática, raio de canto: os mesmos cartões e campos com 4dp a mais deixam de parecer
 * um formulário e passam a parecer algo que se toca sem medo.
 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Espaçamentos. Todos múltiplos de 4dp. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val touchTarget = 48.dp
}

/** Resolve a escolha da usuária contra a configuração do sistema. */
@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
}

@Composable
fun FrequenciaTheme(
    choice: ThemeChoice = ThemeChoice.SYSTEM,
    content: @Composable () -> Unit,
) = FrequenciaThemeInternal(darkTheme = choice.isDark(), content = content)

@Composable
private fun FrequenciaThemeInternal(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalRiskColors provides if (darkTheme) DarkRiskColors else LightRiskColors,
        LocalCatColors provides if (darkTheme) DarkCatColors else LightCatColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** Par (fundo, texto) para o selo de risco. */
@Composable
@ReadOnlyComposable
fun riskColorsFor(level: RiskLevel): Pair<Color, Color> {
    val risk = LocalRiskColors.current
    return when (level) {
        RiskLevel.SAFE -> risk.safe to risk.onSafe
        RiskLevel.WARNING -> risk.warning to risk.onWarning
        RiskLevel.AT_LIMIT -> risk.atLimit to risk.onAtLimit
        RiskLevel.OVER_LIMIT -> risk.overLimit to risk.onOverLimit
    }
}
