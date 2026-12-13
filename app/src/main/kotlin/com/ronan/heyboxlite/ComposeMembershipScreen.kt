package com.ronan.heyboxlite

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ComposeMembershipScreen(
    state: ComposeMembershipUiState,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onCheckout: () -> Unit,
    onRedeem: () -> Unit,
    onPurchases: () -> Unit,
    onRetry: () -> Unit,
    onAmount: (String) -> Unit = {},
) {
    val catalog = state.catalog
    val busy = state.requestInFlight || state.catalogLoading
    WatchPage("\u4f1a\u5458\u670d\u52a1", onBack) {
        if (catalog == null) {
            if (state.catalogLoading) WatchLoading(label = "正在读取会员信息")
            else WatchEmptyState("会员信息暂不可用", icon = R.drawable.il_crown)
        } else {
            MembershipOverview(catalog)
            if (state.catalogLoading) MembershipNotice("\u6b63\u5728\u66f4\u65b0\u4f1a\u5458\u4fe1\u606f")
            if (catalog.products.isNotEmpty()) {
                WatchSectionTitle("\u9009\u62e9\u5957\u9910")
                MembershipProducts(catalog.products, state.selectedSku, !busy, onSelect)
            } else if (!catalog.usesLegacySponsorship()) {
                MembershipNotice("\u6682\u65e0\u53ef\u7528\u5957\u9910")
            }
            if (state.variableSponsorship()) {
                MembershipInput(state.amount, "\u8d5e\u52a9\u91d1\u989d", onAmount,
                    enabled = !busy, keyboardType = KeyboardType.Decimal,
                    placeholder = if (catalog.plan.currency == "CNY") "\u91d1\u989d\uff08\u5143\uff09"
                        else catalog.plan.currency)
                MembershipBodyText(
                    membershipMoney(catalog.plan.minimumAmountCents, catalog.plan.currency) + " - " +
                        membershipMoney(catalog.plan.maximumAmountCents, catalog.plan.currency),
                    muted = true, fontSize = WatchType.CAPTION,
                )
            } else if (catalog.usesLegacySponsorship()) {
                MembershipBodyText(catalog.plan.name, weight = FontWeight.Medium)
                MembershipBodyText(membershipMoney(catalog.plan.amountCents, catalog.plan.currency))
            }
            if (!catalog.checkoutAvailable) MembershipNotice("\u5f53\u524d\u65e0\u6cd5\u521b\u5efa\u8ba2\u5355")
            val amountCents = SponsorshipAmount.parseCents(state.amount,
                catalog.plan.minimumAmountCents, catalog.plan.maximumAmountCents)
            val canCheckout = catalog.checkoutAvailable && !busy &&
                (if (state.variableSponsorship()) SponsorshipAmount.validCents(amountCents)
                    else state.selectedProduct()?.active == true)
            CheckinActionButton(
                text = when {
                    state.requestInFlight -> "\u5904\u7406\u4e2d"
                    state.variableSponsorship() -> "\u786e\u8ba4\u8d5e\u52a9"
                    catalog.entitled -> "\u7eed\u8d39\u4f1a\u5458"
                    else -> "\u5f00\u901a\u4f1a\u5458"
                },
                onClick = onCheckout,
                enabled = canCheckout,
                icon = R.drawable.il_crown,
            )
        }
        MembershipNotice(state.message)
        if (catalog == null || state.message.isNotBlank() || catalog?.checkoutAvailable == false) {
            MembershipRetry(onRetry, !busy)
        }
        CheckinPanel {
            CheckinMenuRow("\u5151\u6362\u4f1a\u5458", R.drawable.il_ticket, onRedeem,
                enabled = !state.requestInFlight, modifier = Modifier.semantics { role = Role.Button })
            CheckinDivider()
            CheckinMenuRow("\u8d2d\u4e70\u8bb0\u5f55", R.drawable.il_history, onPurchases,
                enabled = !state.requestInFlight, modifier = Modifier.semantics { role = Role.Button })
        }
    }
}

@Composable
internal fun MembershipOverview(catalog: CheckinBilling.Membership) {
    CheckinPanel {
        Column(Modifier.padding(horizontal = watchDp(12), vertical = watchDp(9)),
            verticalArrangement = Arrangement.spacedBy(watchDp(5))) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(watchDp(8))) {
                Icon(painterResource(R.drawable.il_crown), "\u4f1a\u5458\u6743\u76ca",
                    tint = LocalHeyboxTheme.current.accent, modifier = Modifier.size(watchDp(WatchIcon.LARGE)))
                MembershipBodyText(membershipTitle(catalog), Modifier.weight(1f),
                    fontSize = WatchType.BODY, weight = FontWeight.SemiBold)
            }
            val details = when {
                catalog.admin && !catalog.entitled -> "\u6743\u76ca\u6682\u672a\u786e\u8ba4"
                !catalog.required && catalog.mode == "free" -> "\u5f53\u524d\u65e0\u9700\u8d2d\u4e70\u4f1a\u5458"
                catalog.entitled && catalog.expiresAt.isNotBlank() ->
                    "\u5230\u671f\u65f6\u95f4 " + membershipDate(catalog.expiresAt)
                !catalog.entitled && catalog.expiresAt.isNotBlank() ->
                    "\u5df2\u5230\u671f " + membershipDate(catalog.expiresAt)
                catalog.entitled -> "\u6743\u76ca\u6709\u6548"
                else -> ""
            }
            if (details.isNotBlank()) MembershipBodyText(details, muted = true, fontSize = WatchType.CAPTION)
            if (catalog.usesVariableSponsorship()) {
                MembershipBodyText("\u81ea\u613f\u8d5e\u52a9\uff0c\u4e0d\u5f71\u54cd\u7b7e\u5230\u6743\u76ca",
                    muted = true, fontSize = WatchType.CAPTION)
            }
        }
    }
}

@Composable
private fun MembershipProducts(
    products: List<CheckinBilling.Product>,
    selectedSku: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val theme = LocalHeyboxTheme.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val priceStyle = TextStyle(fontSize = watchSp(WatchType.SUBTITLE), fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp)
    val priceWidth = products.maxOf { product ->
        with(density) {
            measurer.measure(AnnotatedString(membershipMoney(product.amountCents, product.currency)),
                style = priceStyle).size.width.toDp()
        }
    }
    val minimum = maxOf((96 * theme.textScale * density.fontScale).dp,
        priceWidth + watchDp(40))
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth >= minimum * 2 + watchDp(8)) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(watchDp(8))) {
            products.chunked(columns).forEach { row ->
                val paired = row.size > 1
                Row(Modifier.fillMaxWidth().then(if (paired) Modifier.height(IntrinsicSize.Min) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(watchDp(8))) {
                    row.forEach { product ->
                        MembershipProduct(product, product.sku == selectedSku,
                            enabled && product.active, { onSelect(product.sku) },
                            Modifier.weight(1f).then(if (paired) Modifier.fillMaxHeight() else Modifier),
                            inline = columns == 1)
                    }
                    if (row.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MembershipProduct(
    product: CheckinBilling.Product,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier,
    inline: Boolean,
) {
    val theme = LocalHeyboxTheme.current
    val shape = RoundedCornerShape(watchDp(WatchRadius.MEDIUM))
    val duration = "${product.durationDays} 天"
    val hasSeparateDuration = product.durationDays > 0 &&
        !product.name.replace(" ", "").startsWith("${product.durationDays}天")
    val price = membershipMoney(product.amountCents, product.currency)
    Column(modifier.testTag("membership-product-" + product.sku)
        .clip(shape).background(if (selected) theme.accentSurface else theme.panel)
        .border(BorderStroke(if (selected) 1.dp else 0.5.dp,
            if (selected) theme.accent else theme.hairline), shape)
        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
        .heightIn(min = WatchTouchTarget).padding(watchDp(9)),
        verticalArrangement = Arrangement.spacedBy(watchDp(4), Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(watchDp(5))) {
            WatchLabelValue(Modifier.weight(1f), stackValue = !inline, title = {
                MembershipBodyText(product.name, weight = FontWeight.Medium)
                if (hasSeparateDuration) MembershipBodyText(duration, muted = true, fontSize = WatchType.CAPTION)
            }, value = {
                MembershipBodyText(price, fontSize = WatchType.SUBTITLE, weight = FontWeight.SemiBold)
            })
            if (selected) Icon(painterResource(R.drawable.ic_check), "已选择",
                tint = theme.accent, modifier = Modifier.size(watchDp(WatchIcon.SMALL)))
            else Spacer(Modifier.size(watchDp(WatchIcon.SMALL)))
        }
        if (!product.active) MembershipBodyText("暂不可售", muted = true, fontSize = WatchType.CAPTION)
    }
}

@Composable
internal fun MembershipBodyText(
    text: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    fontSize: Float = WatchType.SECONDARY,
    weight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign? = null,
) {
    Text(text, modifier = modifier,
        color = if (muted) LocalHeyboxTheme.current.muted else LocalHeyboxTheme.current.text,
        fontSize = watchSp(fontSize), lineHeight = watchLineHeight(fontSize),
        fontWeight = weight, letterSpacing = 0.sp, textAlign = textAlign)
}

@Composable
internal fun MembershipNotice(message: String) {
    if (message.isNotBlank()) MembershipBodyText(message,
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        muted = true, fontSize = WatchType.CAPTION)
}

@Composable
internal fun MembershipRetry(onRetry: () -> Unit, enabled: Boolean) {
    WatchActionButton("\u91cd\u8bd5", onRetry, Modifier.fillMaxWidth(),
        enabled = enabled, fontSize = WatchType.SECONDARY, icon = R.drawable.il_refresh)
}
