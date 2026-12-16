package com.owake.alarm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageColors
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Item
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText

/**
 * Unified ColorOS 17 super-rounded squircle corner geometry matching pill controls ("Done", nav bar).
 */
object OwakeShapes {
    val CardRadius = 28.dp
    val Card = CouiShape(28.dp, 3f)
    val InnerCard = CouiShape(20.dp, 3f)
}

/**
 * Consistent 28 dp super-rounded card group matching ColorOS 17 pill harmony across every screen.
 */
@Composable
fun OwakeGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    colors: CouiPageColors = CouiPageDefaults.themeColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = if (title != null) 18.dp else 14.dp, bottom = 2.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.summary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(OwakeShapes.Card)
                .background(colors.card),
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = colors.summary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}

/**
 * Native ColorOS 17 setting row with right-aligned value + up/down arrows and an anchored
 * frosted glass COUI Menu with right-side checkmarks.
 */
@Composable
fun <T> OwakeDropdownRow(
    title: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    dark: Boolean,
    colors: CouiPageColors,
    summary: String? = null,
    trailingPrefix: (@Composable () -> Unit)? = null,
) {
    val anchor = rememberCouiMenuAnchor()
    val source = remember { MutableInteractionSource() }
    var expanded by remember { mutableStateOf(false) }

    val selectedLabel = options.firstOrNull { it.first == selectedValue }?.second ?: ""
    val menuItems = remember(options, selectedValue) {
        options.map { (value, label) ->
            CouiMenuItem(
                value = value,
                text = label,
                selected = value == selectedValue,
            )
        }
    }

    Box {
        Item(
            modifier = Modifier
                .couiMenuAnchor(anchor)
                .couiButtonFeedback(
                    dark = dark,
                    interactionSource = source,
                    enabled = true,
                    list = true,
                    hoverLocked = expanded,
                )
                .clickable(
                    interactionSource = source,
                    indication = null,
                    role = Role.Button,
                ) {
                    anchor.open { expanded = true }
                },
            title = { CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title) },
            summary = if (summary != null) {
                { CouiText(text = summary, kind = CouiTextKind.ItemSummary, color = colors.summary) }
            } else null,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (trailingPrefix != null) {
                        trailingPrefix()
                    }
                    CouiText(
                        text = selectedLabel,
                        kind = CouiTextKind.ItemSummary,
                        color = colors.summary,
                    )
                    CouiIcon(
                        modifier = Modifier.size(16.dp),
                        imageVector = CouiIcons.Outlined.Popup,
                        contentDescription = null,
                        tint = colors.summary,
                    )
                }
            },
        )
        Menu(
            anchor = anchor,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = menuItems,
            showSelectionCheckmark = true,
            onItemClick = { item ->
                expanded = false
                onSelect(item.value)
            },
        )
    }
}
