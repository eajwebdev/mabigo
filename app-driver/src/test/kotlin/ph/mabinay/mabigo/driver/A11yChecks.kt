package ph.mabinay.mabigo.driver

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density

/** Prompt 10 accessibility: content at 1.3x font size, 48 dp targets, labelled controls. */
@Composable
fun FontScale(scale: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) { content() }
}

object A11yChecks {
    private fun ComposeContentTestRule.allNodes(merged: Boolean): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            out += n
            n.children.forEach(::walk)
        }
        // Every window: the screen and any dialog (e.g. the SOS screen).
        onAllNodes(isRoot(), useUnmergedTree = !merged).fetchSemanticsNodes().forEach(::walk)
        return out
    }

    /** Texts cut off by their container (clipped, not intentionally ellipsized). */
    fun clippedTexts(rule: ComposeContentTestRule): List<String> = rule.allNodes(merged = false).mapNotNull { node ->
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return@mapNotNull null
        val last = layout.lineCount - 1
        if (last < 0 || layout.isLineEllipsized(last)) return@mapNotNull null
        // Vertical: cut by a fixed height / maxLines without ellipsis. Horizontal: a line wider than the box.
        val cutVertically = layout.didOverflowHeight
        val cutHorizontally = (0..last).any { layout.multiParagraph.getLineRight(it) - layout.multiParagraph.getLineLeft(it) > layout.size.width + 1f }
        if (cutVertically || cutHorizontally) layout.layoutInput.text.text else null
    }

    /** Clickable controls smaller than 48 x 48 dp (touch bounds include Material's minimum size). */
    fun smallTargets(rule: ComposeContentTestRule, density: Float): List<String> = rule.allNodes(merged = true).mapNotNull { node ->
        if (node.config.getOrNull(SemanticsActions.OnClick) == null) return@mapNotNull null
        val b = node.touchBoundsInRoot
        if (b.width <= 0f || b.height <= 0f) return@mapNotNull null // scrolled out of view
        val minPx = 48 * density - 1
        if (b.width < minPx || b.height < minPx) "${label(node)} (${(b.width / density).toInt()}x${(b.height / density).toInt()} dp)" else null
    }

    /** Clickable controls with neither text nor a content description (TalkBack would say nothing). */
    fun unlabelled(rule: ComposeContentTestRule): List<String> = rule.allNodes(merged = true).mapNotNull { node ->
        if (node.config.getOrNull(SemanticsActions.OnClick) == null) return@mapNotNull null
        if (label(node).isBlank()) "node #${node.id} at ${node.boundsInRoot}" else null
    }

    private fun label(node: SemanticsNode): String {
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        val cd = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
        val state = node.config.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        return listOf(text, cd, state).filter { it.isNotBlank() }.joinToString(" / ")
    }
}
