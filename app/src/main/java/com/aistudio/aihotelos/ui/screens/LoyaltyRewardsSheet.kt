package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.GuestLoyaltyProgress
import com.aistudio.aihotelos.data.LoyaltyRewardItem
import com.aistudio.aihotelos.data.LoyaltyRewardsHelper
import com.aistudio.aihotelos.data.LoyaltyTierSpec
import com.aistudio.aihotelos.data.LoyaltyVoucherEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RewardCategory
import com.aistudio.aihotelos.data.RewardEligibility
import com.aistudio.aihotelos.data.RewardEvaluation
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.shortDate
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoyaltyRewardsSheet(
    propertyConfig: PropertyConfigEntity?,
    guests: List<GuestEntity>,
    vouchers: List<LoyaltyVoucherEntity>,
    preselectedGuest: GuestEntity? = null,
    initialTab: Int = 0,
    onRedeemVoucher: ((guestId: String, reward: LoyaltyRewardItem) -> Unit)? = null,
    onMarkVoucherUsed: ((LoyaltyVoucherEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortedGuests = remember(guests) {
        guests.sortedWith(
            compareByDescending<GuestEntity> { it.loyaltyPoints }
                .thenBy { it.fullName }
        )
    }

    var selectedGuestId by remember(preselectedGuest, sortedGuests) {
        mutableStateOf(
            preselectedGuest?.id
                ?: sortedGuests.firstOrNull()?.id
        )
    }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedCategory by remember { mutableStateOf<RewardCategory?>(null) }
    var pendingRedemption by remember { mutableStateOf<LoyaltyRewardItem?>(null) }
    var copiedVoucherId by remember { mutableStateOf<String?>(null) }

    val activeGuest = remember(selectedGuestId, sortedGuests, preselectedGuest) {
        sortedGuests.firstOrNull { it.id == selectedGuestId } ?: preselectedGuest ?: sortedGuests.firstOrNull()
    }

    val progress = remember(activeGuest?.loyaltyPoints, activeGuest?.loyaltyTier) {
        LoyaltyRewardsHelper.computeProgress(
            points = activeGuest?.loyaltyPoints ?: 0,
            explicitTierId = activeGuest?.loyaltyTier ?: "standard"
        )
    }

    val guestVouchers = remember(vouchers, activeGuest?.id) {
        activeGuest?.let { LoyaltyRewardsHelper.vouchersForGuest(vouchers, it.id) }.orEmpty()
    }
    val activeVoucherCount = remember(guestVouchers) {
        guestVouchers.count { it.status.equals("active", ignoreCase = true) }
    }

    val catalogEvaluations = remember(selectedCategory, activeGuest?.loyaltyPoints, activeGuest?.loyaltyTier) {
        LoyaltyRewardsHelper.filterCatalog(selectedCategory).map { reward ->
            LoyaltyRewardsHelper.evaluateReward(
                guestPoints = activeGuest?.loyaltyPoints ?: 0,
                guestTierId = activeGuest?.loyaltyTier ?: "standard",
                reward = reward
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.loyalty_sheet_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.loyalty_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("loyalty_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (activeGuest == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stars,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("No guest profiles yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Add a guest profile from the Desk tab to track loyalty tiers and redeem reward vouchers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@Column
            }

            // Guest switcher chips
            if (sortedGuests.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    sortedGuests.forEach { g ->
                        FilterChip(
                            selected = selectedGuestId == g.id,
                            onClick = { selectedGuestId = g.id },
                            label = {
                                Text(
                                    "${g.fullName.substringBefore(' ')} · ${formatPoints(g.loyaltyPoints)}",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("loyalty_guest_chip_${g.id}")
                        )
                    }
                }
            }

            // Hero Tier & Points Card
            LoyaltyTierHeroCard(
                guest = activeGuest,
                progress = progress,
                activeVoucherCount = activeVoucherCount,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Tabs
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Rewards", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("loyalty_tab_rewards")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Tier Perks", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("loyalty_tab_perks")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Vouchers ($activeVoucherCount)", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("loyalty_tab_vouchers")
                )
            }

            when (selectedTab) {
                0 -> RewardsCatalogTab(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    evaluations = catalogEvaluations,
                    canRedeem = onRedeemVoucher != null,
                    onRedeemClick = { reward -> pendingRedemption = reward },
                    modifier = Modifier.weight(1f)
                )
                1 -> TierPerksTab(
                    currentTierId = progress.currentTier.id,
                    currentPoints = progress.currentPoints,
                    modifier = Modifier.weight(1f)
                )
                2 -> MyVouchersTab(
                    vouchers = guestVouchers,
                    copiedVoucherId = copiedVoucherId,
                    canMarkUsed = onMarkVoucherUsed != null,
                    onCopyCode = { v ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Loyalty Voucher Code", v.voucherCode))
                        copiedVoucherId = v.id
                    },
                    onShare = { v ->
                        val text = LoyaltyRewardsHelper.buildShareableVoucherText(v, propertyConfig)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Reward Voucher"))
                    },
                    onMarkUsed = { v -> onMarkVoucherUsed?.invoke(v) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    pendingRedemption?.let { reward ->
        val guest = activeGuest ?: return@let
        RedeemVoucherConfirmDialog(
            guest = guest,
            reward = reward,
            onConfirm = {
                onRedeemVoucher?.invoke(guest.id, reward)
                pendingRedemption = null
                selectedTab = 2
            },
            onDismiss = { pendingRedemption = null }
        )
    }
}

@Composable
private fun LoyaltyTierHeroCard(
    guest: GuestEntity,
    progress: GuestLoyaltyProgress,
    activeVoucherCount: Int,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.progressFraction,
        animationSpec = spring(),
        label = "loyalty_tier_progress"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0E3A30),
                            Color(0xFF175544),
                            Color(0xFF1F6E57)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${progress.currentTier.label.uppercase()} · ${progress.currentTier.tagline.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatPoints(progress.currentPoints)} pts",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCFBF4)
                        )
                        Text(
                            text = "${guest.fullName} · ${guest.staysCount} stay${if (guest.staysCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCFBF4).copy(alpha = 0.85f)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("${progress.currentTier.earnMultiplier} Earn", PillTone.GOLD)
                        if (activeVoucherCount > 0) {
                            StatusPill("$activeVoucherCount Active", PillTone.EMERALD)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = ChampagneGold,
                        trackColor = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (progress.nextTier != null) {
                                "${formatPoints(progress.pointsToNextTier)} pts to ${progress.nextTier.label}"
                            } else {
                                "Top tier reached · All privileges unlocked"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCFBF4).copy(alpha = 0.9f)
                        )
                        Text(
                            text = progress.nextTier?.let { "${formatPoints(it.minPoints)} pts" } ?: "MAX",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardsCatalogTab(
    selectedCategory: RewardCategory?,
    onSelectCategory: (RewardCategory?) -> Unit,
    evaluations: List<RewardEvaluation>,
    canRedeem: Boolean,
    onRedeemClick: (LoyaltyRewardItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("loyalty_cat_all")
                )
                RewardCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("loyalty_cat_${cat.id}")
                    )
                }
            }
        }

        items(evaluations, key = { it.reward.id }) { eval ->
            val reward = eval.reward
            val isAvailable = eval.eligibility == RewardEligibility.AVAILABLE
            val icon = when (reward.category) {
                RewardCategory.DINING -> Icons.Rounded.Restaurant
                RewardCategory.UPGRADE -> Icons.Rounded.Upgrade
                RewardCategory.WELLNESS -> Icons.Rounded.Spa
                RewardCategory.STAY_CREDIT -> Icons.Rounded.Hotel
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (isAvailable) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loyalty_reward_card_${reward.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    if (isAvailable) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = if (eval.eligibility == RewardEligibility.TIER_LOCKED) Icons.Rounded.Lock else icon,
                                contentDescription = null,
                                tint = if (isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = reward.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(
                                    text = reward.category.label,
                                    tone = when (reward.category) {
                                        RewardCategory.DINING -> PillTone.GOLD
                                        RewardCategory.UPGRADE -> PillTone.EMERALD
                                        RewardCategory.WELLNESS -> PillTone.AMBER
                                        RewardCategory.STAY_CREDIT -> PillTone.NEUTRAL
                                    }
                                )
                            }
                            Text(
                                text = "Value ${formatInr(reward.monetaryValueInr)} · Min ${eval.requiredTierLabel} tier",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Text(
                        text = reward.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${formatPoints(reward.pointsCost)} pts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (eval.eligibility) {
                                    RewardEligibility.AVAILABLE -> reward.termsNote
                                    RewardEligibility.NEED_POINTS -> "Need ${formatPoints(eval.pointsShort)} more pts"
                                    RewardEligibility.TIER_LOCKED -> "Unlock at ${eval.requiredTierLabel} tier"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (canRedeem) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onRedeemClick(reward) },
                                enabled = isAvailable,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("loyalty_redeem_${reward.id}")
                            ) {
                                Text("Redeem")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun TierPerksTab(
    currentTierId: String,
    currentPoints: Int,
    modifier: Modifier = Modifier
) {
    val currentRank = LoyaltyRewardsHelper.tierSpecFor(currentTierId).rank
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(LoyaltyRewardsHelper.tiers, key = { it.id }) { tier ->
            val isCurrent = tier.id == currentTierId
            val isUnlocked = tier.rank <= currentRank
            TierPerkCard(
                tier = tier,
                isCurrent = isCurrent,
                isUnlocked = isUnlocked,
                currentPoints = currentPoints
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun TierPerkCard(
    tier: LoyaltyTierSpec,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    currentPoints: Int
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    val rangeLabel = tier.maxPoints?.let {
                        "${formatPoints(tier.minPoints)} – ${formatPoints(it)} pts"
                    } ?: "${formatPoints(tier.minPoints)}+ pts"
                    Text(
                        text = "$rangeLabel · ${tier.earnMultiplier} earning",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                when {
                    isCurrent -> StatusPill("Current", PillTone.EMERALD)
                    isUnlocked -> StatusPill("Unlocked", PillTone.GOLD)
                    else -> StatusPill("${formatPoints((tier.minPoints - currentPoints).coerceAtLeast(0))} pts away", PillTone.NEUTRAL)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                tier.perks.forEach { perk ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = perk,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyVouchersTab(
    vouchers: List<LoyaltyVoucherEntity>,
    copiedVoucherId: String?,
    canMarkUsed: Boolean,
    onCopyCode: (LoyaltyVoucherEntity) -> Unit,
    onShare: (LoyaltyVoucherEntity) -> Unit,
    onMarkUsed: (LoyaltyVoucherEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (vouchers.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text("No redeemed vouchers yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Browse the Rewards tab to exchange loyalty points for dining, spa, or upgrade vouchers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(vouchers, key = { it.id }) { voucher ->
            val isActive = voucher.status.equals("active", ignoreCase = true)
            val isCopied = copiedVoucherId == voucher.id

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (isActive) MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loyalty_voucher_card_${voucher.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = voucher.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${voucher.category} · ${formatPoints(voucher.pointsSpent)} pts · Value ${formatInr(voucher.monetaryValueInr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = voucher.status.replaceFirstChar { it.uppercase() },
                            tone = if (isActive) PillTone.EMERALD else PillTone.NEUTRAL
                        )
                    }

                    // Ticket code strip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voucher.voucherCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isCopied) "Copied to clipboard" else "Valid until ${shortDate(voucher.expiresDate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onCopyCode(voucher) },
                                modifier = Modifier.testTag("loyalty_voucher_copy_${voucher.id}")
                            ) {
                                Icon(
                                    imageVector = if (isCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy voucher code",
                                    tint = if (isCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onShare(voucher) },
                                modifier = Modifier.testTag("loyalty_voucher_share_${voucher.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share voucher",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (voucher.notes.isNotBlank()) {
                        Text(
                            text = voucher.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isActive && canMarkUsed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { onMarkUsed(voucher) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("loyalty_voucher_use_${voucher.id}")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mark Redeemed")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun RedeemVoucherConfirmDialog(
    guest: GuestEntity,
    reward: LoyaltyRewardItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val afterPoints = (guest.loyaltyPoints - reward.pointsCost).coerceAtLeast(0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Redeem Reward Voucher?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = reward.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "For ${guest.fullName} · Value ${formatInr(reward.monetaryValueInr)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Current Balance", style = MaterialTheme.typography.bodySmall)
                            Text("${formatPoints(guest.loyaltyPoints)} pts", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Voucher Cost", style = MaterialTheme.typography.bodySmall)
                            Text("-${formatPoints(reward.pointsCost)} pts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Remaining Balance", style = MaterialTheme.typography.labelLarge)
                            Text("${formatPoints(afterPoints)} pts", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Text(
                    text = "Your earned ${guest.loyaltyTier.replaceFirstChar { it.uppercase() }} status tier is preserved when spending points.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("loyalty_confirm_redeem_button")
            ) {
                Text("Confirm & Issue")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun formatPoints(points: Int): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(points)
