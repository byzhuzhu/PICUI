package com.picui.app.ui.more

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.PicuiApplication
import com.picui.app.data.SubscribeItem
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.PageHeader
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.SectionTitle
import com.picui.app.ui.SettingsGroup
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.launch

class SubscriptionsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<SubscribeItem>>(emptyList())
        private set
    /** 账户状态：等级、容量，用于页头三块 */
    var profile by mutableStateOf<com.picui.app.data.UserProfile?>(null)
        private set

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            runCatching { repo.profile() }.onSuccess { profile = it }
        }
        viewModelScope.launch {
            loading = true
            try {
                items = repo.subscribes()
                error = null
            } catch (e: Exception) {
                error = e.message ?: "加载失败"
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun SubscriptionsScreen() {
    val vm: SubscriptionsViewModel = viewModel()
    val membership = vm.items.filter { it.isMembership }
    val storage = vm.items.filter { !it.isMembership }

    RefreshableBox(
        refreshing = vm.loading && vm.items.isNotEmpty(),
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            vm.loading && vm.items.isEmpty() -> LoadingBox()
            vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
            vm.items.isEmpty() -> EmptyBox(
                text = "还没有生效中的套餐",
                description = "在「套餐」页选择会员或存储套餐，购买后这里会显示有效期与容量",
            )
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.PagePadding),
            ) {
                Spacer(Modifier.height(Dimens.Space2))
                PageHeader("我的套餐", "当前生效的会员与存储")

                Spacer(Modifier.height(Dimens.Space3))
                val permanent = membership.any { it.permanent }
                val expiryText = when {
                    permanent -> "永久有效"
                    membership.isNotEmpty() -> membership.mapNotNull { it.expiredAt }.maxOrNull() ?: "-"
                    else -> "未开通"
                }
                val levelText = vm.profile?.groupName ?: if (vm.profile?.isSvip == true) "SVIP" else "普通用户"
                val capacityText = vm.profile?.let { formatSizeKb(it.capacityKb) } ?: "-"

                // 对齐网页 /user/orders：账户等级 / 会员到期 / 存储空间
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                    StatusTile("账户等级", levelText, Modifier.weight(1f))
                    StatusTile("会员到期", expiryText, Modifier.weight(1f))
                    StatusTile("存储空间", capacityText, Modifier.weight(1f))
                }

                if (membership.isNotEmpty()) {
                    SectionTitle("会员套餐")
                    SettingsGroup {
                        membership.forEachIndexed { index, item ->
                            if (index > 0) com.picui.app.ui.RowDivider()
                            SubRow(item)
                        }
                    }
                }

                if (storage.isNotEmpty()) {
                    SectionTitle("存储套餐")
                    SettingsGroup {
                        storage.forEachIndexed { index, item ->
                            if (index > 0) com.picui.app.ui.RowDivider()
                            SubRow(item)
                        }
                    }
                }

                Spacer(Modifier.height(Dimens.Space6))
            }
        }
    }
}

@Composable
private fun StatusTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(AppShapes.CardSmall)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space3),
    ) {
        Text(label, style = AppType.Micro, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = AppType.Subtitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubRow(item: SubscribeItem) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.Space4, vertical = Dimens.Space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (item.isMembership) Icons.Default.Star else Icons.Default.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Dimens.IconSm),
            )
        }
        Spacer(Modifier.width(Dimens.Space3))
        Column(Modifier.weight(1f)) {
            Text(
                item.name ?: "套餐",
                style = AppType.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (item.permanent) "永久有效" else "到期 ${item.expiredAt ?: "-"}",
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!item.isMembership && item.capacity > 0) {
            Text(
                formatSizeKb(item.capacity.toDouble()),
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
