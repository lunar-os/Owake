package com.owake.alarm.ui.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.ScanItemEntry
import com.owake.alarm.ui.components.OwakeGroup

@Composable
fun ScanItemsSheet(
    visible: MutableState<Boolean>,
    items: List<ScanItemEntry>,
    onAddItem: (String) -> Unit,
    onToggleItem: (String, Boolean) -> Unit,
    onDeleteItem: (String) -> Unit,
) {
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors().copy(
        card = if (dark) Color(0xFF242424) else Color.White,
    )
    var draftName by remember { mutableStateOf("") }

    BottomSheet(
        visible = visible,
        titleContent = { CouiText(text = "Scan items", kind = CouiTextKind.SheetTitle) },
        leadingButton = CouiSheetButton(
            onClick = { visible.value = false },
            label = "Done",
            enabled = visible.value,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            OwakeGroup(
                title = "Add item",
                footer = "Works with any everyday object — e.g. \"Kitchen sink\", \"Kettle\", \"Shoes\".",
                colors = pageColors,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CouiTextField(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 2.dp),
                        value = draftName,
                        onValueChange = { draftName = it },
                        placeholder = "Item name",
                    )
                    Spacer(Modifier.width(8.dp))
                    CouiButton(
                        enabled = draftName.isNotBlank(),
                        onClick = {
                            onAddItem(draftName.trim())
                            draftName = ""
                        },
                        style = CouiButtonStyle.Primary,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(CouiIcons.Filled.Add, contentDescription = "Add")
                    }
                }
            }

            OwakeGroup(
                title = "Random pool (${items.count { it.enabled }} active)",
                colors = pageColors,
            ) {
                items.forEachIndexed { idx, entry ->
                    if (idx > 0) Divider()
                    val source = remember(entry.id) { MutableInteractionSource() }
                    Item(
                        modifier = Modifier
                            .couiButtonFeedback(dark, source, enabled = true, list = true)
                            .toggleable(
                                value = entry.enabled,
                                interactionSource = source,
                                indication = null,
                                role = Role.Checkbox,
                            ) { checked -> onToggleItem(entry.id, checked) },
                        title = {
                            CouiText(
                                text = entry.name,
                                kind = CouiTextKind.ItemTitle,
                                color = if (entry.enabled) pageColors.title else pageColors.disabled,
                            )
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Checkbox(checked = entry.enabled, enabled = true)
                                IconButton(onClick = { onDeleteItem(entry.id) }) {
                                    Icon(
                                        imageVector = CouiIcons.Outlined.Delete,
                                        contentDescription = "Delete ${entry.name}",
                                        tint = pageColors.summary,
                                    )
                                }
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
