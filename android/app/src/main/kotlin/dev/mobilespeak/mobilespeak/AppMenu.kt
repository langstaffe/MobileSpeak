package dev.mobilespeak.mobilespeak

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun AppMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = if (palette.material) MaterialTheme.shapes.large else RoundedCornerShape(24.dp),
        containerColor = if (palette.material) palette.colors.surfaceContainer else palette.card,
        content = content,
    )
}

// Anchor to the trailing edge without changing the clickable row or its height.
@Composable
internal fun BoxScope.AppChoiceMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.width(0.dp).fillMaxHeight()) {
            AppMenu(expanded, onDismissRequest, content)
        }
    }
}

@Composable
internal fun AppMenuItem(
    @StringRes title: Int,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    iconColor: Color = if (destructive) palette.disconnect else palette.accent,
    isSelected: Boolean? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 28.dp),
    onClick: () -> Unit,
) {
    // Choice rows keep the checkmark slot even when the option is unselected.
    val leading: (@Composable () -> Unit)? = when {
        isSelected != null -> ({
            Box(Modifier.size(18.dp)) {
                if (isSelected) Icon(UiIcons.Check, null, Modifier.size(18.dp))
            }
        })
        icon != null -> ({ Icon(icon, null, Modifier.size(24.dp)) })
        else -> null
    }
    DropdownMenuItem(
        text = { Text(stringResource(title), fontSize = 17.sp, lineHeight = 22.sp) },
        leadingIcon = leading,
        contentPadding = if (palette.material) MenuDefaults.DropdownMenuItemContentPadding else contentPadding,
        colors = MenuDefaults.itemColors(
            textColor = if (destructive) palette.disconnect else palette.text,
            leadingIconColor = if (isSelected != null) palette.text else iconColor,
        ),
        modifier = if (isSelected == null) Modifier else Modifier.semantics {
            role = Role.RadioButton
            selected = isSelected
        },
        enabled = enabled,
        onClick = onClick,
    )
}
