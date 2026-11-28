package com.picui.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens

/**
 * App 端通用「原子组件」：卡片内的小块、分组列表、容量条、推广卡。
 * 统一圆角/间距/层级，页面里不再各写一套。
 */

/** 分组小标题：左侧一条短竖线 + 文案，可选右侧操作 */
@Composable
fun SectionTitle(
    text: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.Space5, bottom = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 14.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        )
        Spacer(Modifier.width(Dimens.Space2))
        Text(
            text,
            style = AppType.Title,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Text(
                action,
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(AppShapes.Chip)
                    .clickable(onClick = onAction)
                    .padding(horizontal = Dimens.Space2, vertical = Dimens.Space1),
            )
        }
    }
}

/** 方形统计块：图标 + 数字 + 说明 */
@Composable
fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Column(
        modifier = modifier
            .clip(AppShapes.CardSmall)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(
                Dimens.Border,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                AppShapes.CardSmall,
            )
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space3),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Dimens.IconSm))
        Spacer(Modifier.height(Dimens.Space2))
        Text(
            value,
            style = AppType.Stat,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label,
            style = AppType.Micro,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 容量条：百分比 + 轨道 + 已用/总量 */
@Composable
fun CapacityBar(
    usedKb: Double,
    totalKb: Double,
    modifier: Modifier = Modifier,
    showNumbers: Boolean = true,
) {
    val fraction = if (totalKb <= 0) 0f else (usedKb / totalKb).toFloat().coerceIn(0f, 1f)
    val percent = (fraction * 100).toInt()
    val barColor = when {
        percent >= 100 -> MaterialTheme.colorScheme.error
        percent >= 85 -> Color(0xFFF59E0B)
        else -> MaterialTheme.colorScheme.primary
    }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "容量",
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "$percent%",
                style = AppType.Micro,
                color = barColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
        if (showNumbers) {
            Spacer(Modifier.height(6.dp))
            Text(
                "${formatSizeKb(usedKb)} / ${formatSizeKb(totalKb)}",
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 设置分组：一张卡片里若干行，行间发丝分隔 */
@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.Card)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                Dimens.Border,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                AppShapes.Card,
            )
            .padding(vertical = Dimens.Space1),
        content = content,
    )
}

/** 设置行：图标 + 标题 + 可选右值 + 箭头 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    label: String,
    value: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.Space4, vertical = Dimens.Space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(AppShapes.Chip)
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Dimens.IconSm))
        }
        Spacer(Modifier.width(Dimens.Space3))
        Text(label, style = AppType.Body, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (!value.isNullOrBlank()) {
            Text(
                value,
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(Dimens.Space1))
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(Dimens.IconXs),
        )
    }
}

/** 推广 / 提醒条：品牌描边卡，右侧一个箭头 */
@Composable
fun PromoCard(
    title: String,
    description: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.Card)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .border(
                Dimens.Border,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                AppShapes.Card,
            )
            .clickable(onClick = onClick)
            .padding(Dimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Dimens.IconMd),
            )
        }
        Spacer(Modifier.width(Dimens.Space3))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.BodyStrong, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Dimens.Space2))
        Text(action, style = AppType.Caption, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
}

/** 分隔线（分组行之间用） */
@Composable
fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 60.dp, end = Dimens.Space4)
            .height(Dimens.Border)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    )
}

/** 分段控件：等宽两三个选项，选中实心品牌色 */
@Composable
fun SegmentedRow(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.CardSmall)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(AppShapes.ButtonSmall)
                    .background(
                        if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = Dimens.Space2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = AppType.Caption,
                    color = if (active) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
