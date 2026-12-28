package com.example.ui.components.hub

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.system.DockLinkQuickTileSpec
import com.example.core.system.OledBlackoutActivity
import com.example.core.system.OledBlackoutMode
import com.example.core.system.OledBlackoutOverlayController
import com.example.core.system.OledBlackoutPrefs
import com.example.core.system.QuickTilePinHelper
import com.example.ui.components.MachinedCard
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.SecureRandom

private val ToySecureRandom = SecureRandom()

private val MAGIC_8_BALL_ANSWERS = listOf(
    "Yes, definitely",
    "Without a doubt",
    "Looks good",
    "Most likely",
    "Ask again later",
    "Hard to tell now",
    "Don't count on it",
    "Very doubtful",
    "Go for it!",
    "Better wait a bit"
)

/**
 * Interactive Hub Toys section containing animated desk/couch micro-utilities (Dice Roller,
 * Coin Flip, Decision Oracle & Random Picker, Tap Tally Counter) plus a 1-tap "Add to Quick Panel"
 * manager for all DockLink Quick Settings tiles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HubToysCard(
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // 1. Dice Roller state
    val diceSidesOptions = remember { listOf(4, 6, 8, 10, 12, 20, 100) }
    var selectedSides by rememberSaveable { mutableIntStateOf(6) }
    var diceCount by rememberSaveable { mutableIntStateOf(2) }
    var currentRolls by remember { mutableStateOf(listOf(3, 5)) }
    var diceRollNonce by rememberSaveable { mutableIntStateOf(0) }
    val rollHistory = remember { mutableStateListOf<String>() }

    // 2. Coin Flip state
    var lastCoinHeads by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var headsCount by rememberSaveable { mutableIntStateOf(0) }
    var tailsCount by rememberSaveable { mutableIntStateOf(0) }
    var coinStreak by rememberSaveable { mutableIntStateOf(0) }
    var coinFlipNonce by rememberSaveable { mutableIntStateOf(0) }
    val coinSpinDeg = remember { Animatable(0f) }
    val coinHopPx = remember { Animatable(0f) }
    val coinScale = remember { Animatable(1f) }

    LaunchedEffect(coinFlipNonce) {
        if (coinFlipNonce == 0) return@LaunchedEffect
        val hopHeight = with(density) { -18.dp.toPx() }
        launch {
            coinSpinDeg.snapTo(0f)
            coinSpinDeg.animateTo(
                targetValue = 720f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
            coinSpinDeg.snapTo(0f)
        }
        launch {
            coinHopPx.animateTo(hopHeight, animationSpec = tween(190, easing = FastOutSlowInEasing))
            coinHopPx.animateTo(
                0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            coinScale.snapTo(1.16f)
            coinScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // 3. Decision & Random Picker state
    var oracleAnswer by rememberSaveable { mutableStateOf<String?>(null) }
    var oracleNonce by rememberSaveable { mutableIntStateOf(0) }
    val oracleShakePx = remember { Animatable(0f) }

    LaunchedEffect(oracleNonce) {
        if (oracleNonce == 0) return@LaunchedEffect
        val amp = with(density) { 8.dp.toPx() }
        for (target in listOf(-amp, amp, -amp * 0.6f, amp * 0.6f, -amp * 0.25f, 0f)) {
            oracleShakePx.animateTo(target, animationSpec = tween(durationMillis = 42))
        }
    }

    var rngMinText by rememberSaveable { mutableStateOf("1") }
    var rngMaxText by rememberSaveable { mutableStateOf("100") }
    var rngResult by rememberSaveable { mutableStateOf<Int?>(null) }
    var rngPopNonce by rememberSaveable { mutableIntStateOf(0) }
    val rngPopScale = remember { Animatable(1f) }

    LaunchedEffect(rngPopNonce) {
        if (rngPopNonce == 0) return@LaunchedEffect
        rngPopScale.snapTo(1.22f)
        rngPopScale.animateTo(
            1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    var choicesInput by rememberSaveable { mutableStateOf("Pizza, Sushi, Tacos, Burgers") }
    var pickedChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var choiceNonce by rememberSaveable { mutableIntStateOf(0) }
    val choiceScale = remember { Animatable(1f) }

    LaunchedEffect(choiceNonce) {
        if (choiceNonce == 0) return@LaunchedEffect
        choiceScale.snapTo(0.86f)
        choiceScale.animateTo(
            1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    // 4. Tap Tally state
    var tallyCount by rememberSaveable { mutableIntStateOf(0) }
    var tallyNonce by rememberSaveable { mutableIntStateOf(0) }
    val tallyScale = remember { Animatable(1f) }

    LaunchedEffect(tallyNonce) {
        if (tallyNonce == 0) return@LaunchedEffect
        tallyScale.snapTo(1.24f)
        tallyScale.animateTo(
            1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // CARD 1: DICE ROLLER
        MachinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.toys_dice_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "D$selectedSides × $diceCount · Total ${currentRolls.sum()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            QuickTilePinHelper.requestAddTile(
                                context = context,
                                spec = DockLinkQuickTileSpec.DICE_ROLL,
                                onFeedback = onNotify
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toys_pin_dice_tile_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_add_to_quick_panel), maxLines = 1)
                    }
                }

                // Die sides selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    diceSidesOptions.forEach { sides ->
                        FilterChip(
                            selected = selectedSides == sides,
                            onClick = {
                                selectedSides = sides
                                currentRolls = List(diceCount) { ToySecureRandom.nextInt(sides) + 1 }
                                diceRollNonce += 1
                            },
                            label = { Text("D$sides", style = MonoTextStyle) },
                            modifier = Modifier.testTag("toys_dice_d$sides")
                        )
                    }
                }

                // Dice count + Roll button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (diceCount > 1) {
                                    diceCount -= 1
                                    currentRolls = currentRolls.take(diceCount)
                                }
                            },
                            enabled = diceCount > 1,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toys_dice_count_dec")
                        ) { Text("-") }

                        Text(
                            text = "${diceCount}×",
                            style = MonoTextStyle,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        OutlinedButton(
                            onClick = {
                                if (diceCount < 6) {
                                    diceCount += 1
                                    currentRolls = currentRolls + (ToySecureRandom.nextInt(selectedSides) + 1)
                                }
                            },
                            enabled = diceCount < 6,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toys_dice_count_inc")
                        ) { Text("+") }
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val rolled = List(diceCount) { ToySecureRandom.nextInt(selectedSides) + 1 }
                            currentRolls = rolled
                            diceRollNonce += 1
                            val entry = "${diceCount}D$selectedSides: ${rolled.joinToString("+")} = ${rolled.sum()}"
                            rollHistory.add(0, entry)
                            if (rollHistory.size > 5) rollHistory.removeAt(rollHistory.lastIndex)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("toys_dice_roll_btn")
                    ) {
                        Text(stringResource(R.string.toys_roll_dice))
                    }
                }

                // Animated visual dice display
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    currentRolls.forEachIndexed { index, value ->
                        DieFaceTile(
                            value = value,
                            sides = selectedSides,
                            index = index,
                            rollNonce = diceRollNonce
                        )
                    }
                }

                if (rollHistory.isNotEmpty()) {
                    Text(
                        text = rollHistory.joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // CARD 2: COIN FLIP (HEADS / TAILS)
        MachinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.toys_coin_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Heads $headsCount · Tails $tailsCount" +
                                if (coinStreak >= 2) " · ${coinStreak}× streak" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            QuickTilePinHelper.requestAddTile(
                                context = context,
                                spec = DockLinkQuickTileSpec.COIN_FLIP,
                                onFeedback = onNotify
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toys_pin_coin_tile_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_add_to_quick_panel), maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val cameraDistancePx = 12f * density.density
                    Surface(
                        shape = CircleShape,
                        color = when (lastCoinHeads) {
                            true -> MaterialTheme.colorScheme.primaryContainer
                            false -> MaterialTheme.colorScheme.secondaryContainer
                            null -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        border = BorderStroke(
                            2.dp,
                            when (lastCoinHeads) {
                                true -> MaterialTheme.colorScheme.primary
                                false -> MaterialTheme.colorScheme.secondary
                                null -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer {
                                rotationY = coinSpinDeg.value
                                translationY = coinHopPx.value
                                scaleX = coinScale.value
                                scaleY = coinScale.value
                                cameraDistance = cameraDistancePx
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when (lastCoinHeads) {
                                    true -> "HEADS"
                                    false -> "TAILS"
                                    null -> "COIN"
                                },
                                style = MonoTextStyle,
                                fontWeight = FontWeight.Bold,
                                color = when (lastCoinHeads) {
                                    true -> MaterialTheme.colorScheme.onPrimaryContainer
                                    false -> MaterialTheme.colorScheme.onSecondaryContainer
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val heads = ToySecureRandom.nextBoolean()
                                coinStreak = if (lastCoinHeads == heads) coinStreak + 1 else 1
                                lastCoinHeads = heads
                                if (heads) headsCount++ else tailsCount++
                                coinFlipNonce += 1
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("toys_coin_flip_btn")
                        ) {
                            Text(stringResource(R.string.toys_flip_coin))
                        }

                        if (headsCount + tailsCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    lastCoinHeads = null
                                    headsCount = 0
                                    tailsCount = 0
                                    coinStreak = 0
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("toys_coin_reset_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_reset))
                            }
                        }
                    }
                }
            }
        }

        // CARD 3: DECISION PICKER, RANDOM NUMBER & TAP COUNTER
        MachinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.toys_random_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                // Magic 8-Ball / Quick Decision
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            oracleAnswer = MAGIC_8_BALL_ANSWERS[ToySecureRandom.nextInt(MAGIC_8_BALL_ANSWERS.size)]
                            oracleNonce += 1
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toys_oracle_btn")
                    ) {
                        Text(stringResource(R.string.toys_ask_oracle))
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .graphicsLayer { translationX = oracleShakePx.value }
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            AnimatedContent(
                                targetState = oracleAnswer to oracleNonce,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180))) togetherWith
                                        fadeOut(tween(90))
                                },
                                label = "oracleAnswerTransition"
                            ) { (answer, _) ->
                                Text(
                                    text = answer ?: "Tap for a quick Yes / No answer",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (answer != null) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (answer != null) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Random Number Generator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = rngMinText,
                        onValueChange = { rngMinText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(7) },
                        label = { Text("Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toys_rng_min")
                    )
                    OutlinedTextField(
                        value = rngMaxText,
                        onValueChange = { rngMaxText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(7) },
                        label = { Text("Max") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toys_rng_max")
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val a = rngMinText.toIntOrNull() ?: 1
                            val b = rngMaxText.toIntOrNull() ?: 100
                            val lo = minOf(a, b)
                            val hi = maxOf(a, b)
                            val span = (hi.toLong() - lo.toLong() + 1L).coerceAtLeast(1L)
                            rngResult = (lo.toLong() + (ToySecureRandom.nextLong().and(Long.MAX_VALUE) % span)).toInt()
                            rngPopNonce += 1
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .graphicsLayer {
                                scaleX = rngPopScale.value
                                scaleY = rngPopScale.value
                            }
                            .testTag("toys_rng_draw_btn")
                    ) {
                        Text(rngResult?.toString() ?: "Draw")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Choice Spinner
                OutlinedTextField(
                    value = choicesInput,
                    onValueChange = { choicesInput = it },
                    label = { Text(stringResource(R.string.toys_choices_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toys_choices_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val items = choicesInput
                                .split(",", "\n", ";")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            if (items.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                pickedChoice = items[ToySecureRandom.nextInt(items.size)]
                                choiceNonce += 1
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toys_pick_choice_btn")
                    ) {
                        Text(stringResource(R.string.toys_pick_one))
                    }
                    if (pickedChoice != null) {
                        Text(
                            text = "Winner: $pickedChoice",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    scaleX = choiceScale.value
                                    scaleY = choiceScale.value
                                }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Quick Tap Tally Counter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.toys_tally_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = tallyCount.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.graphicsLayer {
                                scaleX = tallyScale.value
                                scaleY = tallyScale.value
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                tallyCount = 0
                                tallyNonce += 1
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toys_tally_reset")
                        ) { Text(stringResource(R.string.action_reset)) }
                        OutlinedButton(
                            onClick = {
                                tallyCount -= 1
                                tallyNonce += 1
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toys_tally_dec")
                        ) { Text("-1") }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                tallyCount += 1
                                tallyNonce += 1
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toys_tally_inc")
                        ) { Text("+1") }
                    }
                }
            }
        }

        // CARD 4: 1-TAP ADD TO QUICK PANEL MANAGER
        MachinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.toys_quick_panel_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.toys_quick_panel_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                var oledTileExpanded by rememberSaveable { mutableStateOf(false) }
                val oledConfig by OledBlackoutPrefs.configFlow.collectAsState()
                val overlayActive by OledBlackoutOverlayController.isOverlayActiveFlow.collectAsState()
                var hasOverlayPerm by remember { mutableStateOf(OledBlackoutOverlayController.canDrawOverlays(context)) }
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(Unit) {
                    OledBlackoutPrefs.load(context)
                }
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasOverlayPerm = OledBlackoutOverlayController.canDrawOverlays(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockLinkQuickTileSpec.entries.forEach { spec ->
                        val isOledSpec = spec == DockLinkQuickTileSpec.OLED_BLACKOUT
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isOledSpec && (oledTileExpanded || overlayActive)) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isOledSpec) {
                                                Modifier
                                                    .clickable { oledTileExpanded = !oledTileExpanded }
                                                    .testTag("toys_oled_tile_expand_toggle")
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(spec.iconRes),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(spec.labelRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isOledSpec) {
                                                Icon(
                                                    imageVector = if (oledTileExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isOledSpec) {
                                                val modeLbl = if (oledConfig.mode == OledBlackoutMode.OVERLAY) {
                                                    stringResource(R.string.oled_mode_overlay_short)
                                                } else {
                                                    stringResource(R.string.oled_mode_touch_lock_short)
                                                }
                                                "$modeLbl · ${oledConfig.normalizedDimPercent}%"
                                            } else {
                                                spec.summary
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            QuickTilePinHelper.requestAddTile(
                                                context = context,
                                                spec = spec,
                                                onFeedback = onNotify
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("toys_add_tile_${spec.name.lowercase()}")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_add))
                                    }
                                }

                                if (isOledSpec) {
                                    AnimatedVisibility(visible = oledTileExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                            // Both modes: Touch Lock (zero-permission isolated) + Stay-Active Overlay
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                FilterChip(
                                                    selected = oledConfig.mode == OledBlackoutMode.TOUCH_LOCK,
                                                    onClick = {
                                                        OledBlackoutPrefs.save(
                                                            context,
                                                            oledConfig.copy(mode = OledBlackoutMode.TOUCH_LOCK)
                                                        )
                                                        OledBlackoutActivity.requestTileRefresh(context)
                                                    },
                                                    label = {
                                                        Text(
                                                            text = stringResource(R.string.oled_mode_touch_lock_short),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("oled_mode_touch_lock_chip")
                                                )
                                                FilterChip(
                                                    selected = oledConfig.mode == OledBlackoutMode.OVERLAY,
                                                    onClick = {
                                                        OledBlackoutPrefs.save(
                                                            context,
                                                            oledConfig.copy(mode = OledBlackoutMode.OVERLAY)
                                                        )
                                                        OledBlackoutActivity.requestTileRefresh(context)
                                                    },
                                                    label = {
                                                        Text(
                                                            text = stringResource(R.string.oled_mode_overlay_short),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("oled_mode_overlay_chip")
                                                )
                                            }

                                            Text(
                                                text = when {
                                                    oledConfig.mode == OledBlackoutMode.TOUCH_LOCK ->
                                                        stringResource(R.string.oled_mode_touch_lock_desc)
                                                    !hasOverlayPerm ->
                                                        stringResource(R.string.oled_mode_overlay_perm_needed)
                                                    else ->
                                                        stringResource(R.string.oled_mode_overlay_desc)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            // 10% - 100% Blackout / Non-OLED Dim Level
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = if (oledConfig.normalizedDimPercent >= 100) {
                                                        stringResource(R.string.oled_dim_level_full_label)
                                                    } else {
                                                        stringResource(
                                                            R.string.oled_dim_level_pct_label,
                                                            oledConfig.normalizedDimPercent
                                                        )
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    listOf(100, 90, 50, 25, 10).forEach { pct ->
                                                        FilterChip(
                                                            selected = oledConfig.normalizedDimPercent == pct,
                                                            onClick = {
                                                                val next = OledBlackoutPrefs.save(
                                                                    context,
                                                                    oledConfig.copy(dimPercent = pct)
                                                                )
                                                                if (overlayActive) {
                                                                    OledBlackoutOverlayController.startOverlay(
                                                                        context,
                                                                        next.dimPercent,
                                                                        next.overlayTouchLock
                                                                    )
                                                                }
                                                                OledBlackoutActivity.requestTileRefresh(context)
                                                            },
                                                            label = {
                                                                Text(
                                                                    text = if (pct == 100) "100% OLED" else "$pct%",
                                                                    style = MonoTextStyle,
                                                                    maxLines = 1,
                                                                    softWrap = false
                                                                )
                                                            },
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("oled_dim_preset_$pct")
                                                        )
                                                    }
                                                }
                                                Slider(
                                                    value = oledConfig.normalizedDimPercent.toFloat(),
                                                    onValueChange = { raw ->
                                                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(10, 100)
                                                        OledBlackoutPrefs.save(
                                                            context,
                                                            oledConfig.copy(dimPercent = snapped)
                                                        )
                                                    },
                                                    onValueChangeFinished = {
                                                        val cur = OledBlackoutPrefs.current(context)
                                                        if (overlayActive) {
                                                            OledBlackoutOverlayController.startOverlay(
                                                                context,
                                                                cur.dimPercent,
                                                                cur.overlayTouchLock
                                                            )
                                                        }
                                                        OledBlackoutActivity.requestTileRefresh(context)
                                                    },
                                                    valueRange = 10f..100f,
                                                    steps = 17,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("oled_dim_level_slider")
                                                )
                                            }

                                            if (oledConfig.mode == OledBlackoutMode.OVERLAY &&
                                                oledConfig.normalizedDimPercent < 100
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.oled_overlay_block_touches_toggle),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Switch(
                                                        checked = oledConfig.overlayTouchLock,
                                                        onCheckedChange = { checked ->
                                                            val next = OledBlackoutPrefs.save(
                                                                context,
                                                                oledConfig.copy(overlayTouchLock = checked)
                                                            )
                                                            if (overlayActive) {
                                                                OledBlackoutOverlayController.startOverlay(
                                                                    context,
                                                                    next.dimPercent,
                                                                    next.overlayTouchLock
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("oled_overlay_touch_lock_switch")
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (overlayActive) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            OledBlackoutOverlayController.stopOverlay(context)
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("oled_stop_overlay_btn")
                                                    ) {
                                                        Text(stringResource(R.string.action_turn_off), maxLines = 1)
                                                    }
                                                } else if (oledConfig.mode == OledBlackoutMode.OVERLAY && !hasOverlayPerm) {
                                                    Button(
                                                        onClick = {
                                                            runCatching {
                                                                context.startActivity(
                                                                    OledBlackoutOverlayController.createOverlayPermissionIntent(context)
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("oled_grant_overlay_btn")
                                                    ) {
                                                        Text(stringResource(R.string.oled_action_grant_overlay), maxLines = 1)
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = {
                                                            val cur = OledBlackoutPrefs.current(context)
                                                            if (cur.mode == OledBlackoutMode.OVERLAY) {
                                                                OledBlackoutOverlayController.startOverlay(
                                                                    context = context,
                                                                    dimPercent = cur.dimPercent,
                                                                    touchLock = cur.overlayTouchLock
                                                                )
                                                            } else {
                                                                context.startActivity(
                                                                    OledBlackoutActivity.createLaunchIntent(
                                                                        context,
                                                                        cur.dimPercent
                                                                    )
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("oled_launch_blackout_btn")
                                                    ) {
                                                        Text(
                                                            text = if (oledConfig.normalizedDimPercent >= 100) {
                                                                stringResource(R.string.oled_action_start_blackout)
                                                            } else {
                                                                stringResource(
                                                                    R.string.oled_action_start_dimmer_fmt,
                                                                    oledConfig.normalizedDimPercent
                                                                )
                                                            },
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DieFaceTile(
    value: Int,
    sides: Int,
    index: Int,
    rollNonce: Int
) {
    var displayedValue by remember(value) { mutableIntStateOf(value) }
    val tiltDeg = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }
    val hopPx = remember { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(rollNonce, value) {
        if (rollNonce == 0) {
            displayedValue = value
            return@LaunchedEffect
        }
        val staggerMs = (index * 30L).coerceAtMost(150L)
        if (staggerMs > 0L) delay(staggerMs)
        val hopHeight = with(density) { -8.dp.toPx() }
        val spinSign = if (index % 2 == 0) 1f else -1f

        launch {
            tiltDeg.snapTo(spinSign * -16f)
            tiltDeg.animateTo(
                0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            hopPx.snapTo(hopHeight)
            hopPx.animateTo(
                0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            scaleAnim.snapTo(0.84f)
            scaleAnim.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        // Brief playful tumble flutter before settling cleanly on the true rolled value
        repeat(3) {
            displayedValue = ToySecureRandom.nextInt(sides) + 1
            delay(42L)
        }
        displayedValue = value
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer {
                rotationZ = tiltDeg.value
                translationY = hopPx.value
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
    ) {
        if (sides == 6 && displayedValue in 1..6) {
            val pipColor = MaterialTheme.colorScheme.onSurface
            val pips = when (displayedValue) {
                1 -> setOf(4)
                2 -> setOf(0, 8)
                3 -> setOf(0, 4, 8)
                4 -> setOf(0, 2, 6, 8)
                5 -> setOf(0, 2, 4, 6, 8)
                else -> setOf(0, 2, 3, 5, 6, 8)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (row in 0..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0..2) {
                            val idx = row * 3 + col
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (idx in pips) pipColor else pipColor.copy(alpha = 0f))
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = displayedValue.toString(),
                    style = MonoTextStyle.copy(fontSize = 18.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "D$sides",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
