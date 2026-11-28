package com.picui.app.ui.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import com.picui.app.ui.violation.ViolationScreen

enum class SubPage(val title: String) {
    VIOLATIONS("违规记录"),
    ALBUMS("我的相册"),
    SHARES("我的分享"),
    TOKENS("API Token"),
    SUBSCRIBES("我的套餐"),
    ORDERS("订单记录"),
    PLANS("购买服务"),
    REDEEM("兑换码"),
    TICKETS("我的工单"),
    SETTINGS("账号设置"),
    UPDATES("版本更新"),
}

@Composable
fun SubPageHost(page: SubPage, onBack: () -> Unit) {
    // 物理返回键 / 手势返回都回到上一级
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = Dimens.Space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 圆形返回键：比裸箭头更像「可点区域」，也和卡片的圆角构成呼应
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    modifier = Modifier.size(Dimens.IconMd),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(Dimens.Space3))
            Text(
                page.title,
                style = AppType.Headline,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        )

        Box(Modifier.weight(1f)) {
            when (page) {
                SubPage.VIOLATIONS -> ViolationScreen(showHeader = false)
                SubPage.ALBUMS -> AlbumsScreen()
                SubPage.SHARES -> SharesScreen()
                SubPage.TOKENS -> TokensScreen()
                SubPage.SUBSCRIBES -> SubscriptionsScreen()
                SubPage.ORDERS -> OrdersScreen()
                SubPage.PLANS -> PlansScreen()
                SubPage.REDEEM -> RedeemScreen()
                SubPage.TICKETS -> TicketsScreen()
                SubPage.SETTINGS -> SettingsScreen()
                SubPage.UPDATES -> UpdatesScreen()
            }
        }
    }
}
