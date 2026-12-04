package dev.waldq.rostelekom.ui.services

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.waldq.rostelekom.di.AppContainer
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto
import dev.waldq.rostelekom.ui.admin.TariffForm
import dev.waldq.rostelekom.ui.components.toRuDate
import kotlin.uuid.Uuid

// --------------------------------------------------
// ROUTE
// --------------------------------------------------

@Composable
fun TariffsRoute(
) {
    val viewModel: TariffsViewModel = viewModel{ TariffsViewModel(
        tariffsRepository = AppContainer.tariffsRepository,
    ) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current

    // Триггерит загрузку каждый раз, когда экран становится активным (ON_RESUME)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.load()
    }

    when (val state = uiState) {
        is TariffsUiState.Loading -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Загрузка")
        }

        is TariffsUiState.Content -> TariffsScreen(
            content = state,
            onChangeSelectedCategory = viewModel::changeSelectedCategory,
            onSwitchTariff = viewModel::switchTariff,
            onSubscribe = viewModel::subscribe,
            onCancelSubscription = viewModel::cancelSubscription,
            onChangeShowCurrentTariffDetails = viewModel::changeShowCurrentTariffDetails,
            onChangePendingTariff = viewModel::changePendingTariff
        )
        is TariffsUiState.Error -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(state.message)
        }
    }
}

// --------------------------------------------------
// MAIN SCREEN
// --------------------------------------------------

@Composable
fun TariffsScreen(
    content: TariffsUiState.Content,
    onChangeSelectedCategory: (TariffCategory) -> Unit,
    onSwitchTariff: (Uuid, Uuid) -> Unit,
    onSubscribe: (Uuid) -> Unit,
    onCancelSubscription: (Uuid) -> Unit,
    onChangeShowCurrentTariffDetails: () -> Unit,
    onChangePendingTariff: (TariffDto?) -> Unit,
) {
    val categories = content.tariffsByCategory.keys

    val selectedCategory = content.selectedCategory

    val pendingTariff = content.pendingTariff

    val subscriptions = content.subscriptionByCategory

    val tariffs = content.tariffsByCategory

    val showCurrentTariffDetails = content.showCurrentTariffDetails

    Scaffold() { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {

            // TOP BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Тарифы",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {

                // CATEGORY SELECTOR
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = categories.toList().sorted(),
                        key = { it }
                    ) { category ->
                        val selected = selectedCategory == category

                        Surface(
                            modifier = Modifier.clickable {
                                onChangeSelectedCategory(category)
                            },
                            shape = RoundedCornerShape(24.dp),
                            color = if (selected)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = category.type,
                                modifier = Modifier.padding(
                                    horizontal = 18.dp,
                                    vertical = 12.dp
                                ),
                                color = if (selected)
                                    Color.White
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                val mySubscription = subscriptions[selectedCategory]
                // CURRENT TARIFF
                if (mySubscription != null) {
                    CurrentTariffCard(
                        pairOfTariffAndNextCharge = mySubscription,
                        onClick = onChangeShowCurrentTariffDetails,
                    )
                } else {
                    EmptyTariffCard(selectedCategory)
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Выберите подходящий вариант",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(16.dp))

                // TARIFF CAROUSEL
                key(selectedCategory) {
                    val tariffList = tariffs[selectedCategory].orEmpty()

                    val pagerState = rememberPagerState(
                        pageCount = { tariffList.size }
                    )

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 28.dp),
                        pageSpacing = 14.dp,
                        pageSize = PageSize.Fixed(290.dp)
                    ) { page ->
                        val tariff = tariffList[page]
                        TariffCard(
                            tariff = tariff,
                            isCurrent = tariff.id == mySubscription?.first?.id,
                            onClick = {
                                onChangePendingTariff(tariff)
                            }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // PAGE INDICATOR
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(tariffList.size) { index ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(
                                        width = if (pagerState.currentPage == index)
                                            22.dp else 8.dp,
                                        height = 8.dp
                                    )
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (pagerState.currentPage == index)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            Color.LightGray
                                    )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(30.dp))
            }
        }

        if (showCurrentTariffDetails) {
            val mySubscription = subscriptions[selectedCategory]
            if (mySubscription != null) {
                CurrentTariffDetailsDialog(
                    pairOfTariffAndNextCharge = mySubscription,
                    onDismiss = onChangeShowCurrentTariffDetails,
                    onCancelSubscription = {
                        onCancelSubscription(mySubscription.third)
                        onChangeShowCurrentTariffDetails()
                    }
                )
            }
        }

        // CHANGE TARIFF DIALOG
        pendingTariff?.let { tariffToConfirm ->
            val mySubscription = subscriptions[selectedCategory]

            if (mySubscription != null) {
                TariffChangeDialog(
                    oldTariff = mySubscription,
                    newTariff = tariffToConfirm,
                    onDismiss = { onChangePendingTariff(null) },
                    onConfirm = {
                        onSwitchTariff(tariffToConfirm.id, mySubscription.third)
                        onChangePendingTariff(null)
                    }
                )
            } else {
                TariffSubscribeDialog(
                    newTariff = tariffToConfirm,
                    onDismiss = { onChangePendingTariff(null) },
                    onConfirm = {
                        onSubscribe(tariffToConfirm.id)
                        onChangePendingTariff(null)
                    }
                )
            }
        }
    }
}

// --------------------------------------------------
// CURRENT TARIFF
// --------------------------------------------------

@Composable
private fun CurrentTariffCard(
    pairOfTariffAndNextCharge: Triple<TariffDto, String, Uuid>,
    onClick: () -> Unit
) {
    val tariff = TariffForm.from(pairOfTariffAndNextCharge.first)
    val nextCharge = pairOfTariffAndNextCharge.second

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF6412E8),
                        Color(0xFF9B43F5)
                    )
                )
            )
            .clickable { onClick() }
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "ВАШ ТАРИФ",
                    color = Color.White.copy(alpha = 0.75f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                Column(
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "СЛЕДУЮЩЕЕ СПИСАНИЕ",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = toRuDate(nextCharge),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = tariff.name,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = tariff.featureLines().joinToString(separator = " • "),
                color = Color.White,
                fontSize = 15.sp
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "${tariff.price} ₽ / ${tariff.period.ru}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
    }
}

@Composable
private fun CurrentTariffDetailsDialog(
    pairOfTariffAndNextCharge: Triple<TariffDto, String, Uuid>,
    onDismiss: () -> Unit,
    onCancelSubscription: () -> Unit
) {
    val tariff = TariffForm.from(pairOfTariffAndNextCharge.first)
    val nextCharge = pairOfTariffAndNextCharge.second

    var showCancelConfirmation by remember {
        mutableStateOf(false)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "МОЯ ПОДПИСКА",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "✕",
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable { onDismiss() }
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = tariff.name,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "${tariff.price} ₽ / ${tariff.period.ru}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(22.dp))

            Text(
                text = "Что входит в тариф",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(12.dp))

            tariff.featureLines().forEach { feature ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "✓",
                        color = Color(0xFF22A06B),
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.width(10.dp))

                    Text(
                        text = feature,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Информация о списании",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Следующее списание: ${toRuDate(nextCharge)}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Стоимость подписки: ${tariff.price} ₽ / ${tariff.period.ru}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(24.dp))

            if (showCancelConfirmation) {
                Text(
                    text = "Вы действительно хотите отключить подписку?",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "После подтверждения подписка будет отключена. Условия фактического отключения зависят от обработки запроса сервером.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                OutlinedButton(
                    onClick = { showCancelConfirmation = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Нет, оставить подписку")
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = onCancelSubscription,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD32F2F)
                    )
                ) {
                    Text("Да, отключить")
                }
            } else {
                OutlinedButton(
                    onClick = { showCancelConfirmation = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFD32F2F)
                    )
                ) {
                    Text("Отключить подписку")
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

@Composable
private fun EmptyTariffCard(
    category: TariffCategory,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .height(440.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF292A42),
                        Color(0xFF444568),
                        Color(0xFF68698F)
                    )
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "＋",
                    fontSize = 42.sp,
                    color = Color.White
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "Пока нет подписок",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "У вас пока нет активных подписок в категории «${category.type}».",
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// --------------------------------------------------
// TARIFF CARD
// --------------------------------------------------

@Composable
private fun TariffCard(
    tariff: TariffDto,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val tariffDescription = TariffForm.from(tariff)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        tariffDescription.accent.color,
                        tariffDescription.accent.color.copy(alpha = 0.82f),
                        tariffDescription.accent.color
                    )
                )
            )
            .clickable { if (!isCurrent) onClick() }
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {

            Text(
                text = tariffDescription.category.type.uppercase(),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = tariffDescription.name,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = tariffDescription.description,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            Spacer(Modifier.height(18.dp))

            tariffDescription.featureLines().forEach { feature ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(bottom = 7.dp)
                ) {
                    Text("•", color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = feature,
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${tariffDescription.price} ₽",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    text = "/${tariffDescription.period.ru}",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { if (!isCurrent) onClick() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF171329),
                    // Красивый светло-серый из темы
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    // Темно-серый текст для контраста
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                ),
                enabled = !isCurrent,

            ) {
                Text(
                    text = if (isCurrent) "Подключён" else "Подключить",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// --------------------------------------------------
// CHANGE TARIFF DIALOG
// --------------------------------------------------


@Composable
private fun TariffChangeDialog(
    oldTariff: Triple<TariffDto, String, Uuid>,
    newTariff: TariffDto,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val oldTariffDescription = TariffForm.from(oldTariff.first)
    val oldTariffNextCharge = oldTariff.second
    val newTariffDescription = TariffForm.from(newTariff)

    val oldFeatures = oldTariffDescription.featureLines()
    val newFeatures = newTariffDescription.featureLines()

    val addedFeatures = newFeatures.filterNot {
        it in oldFeatures
    }

    val removedFeatures = oldFeatures.filterNot {
        it in newFeatures
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {

            // HEADER
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "СМЕНА ТАРИФА",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "${oldTariffDescription.name} → ${newTariffDescription.name}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "✕",
                    modifier = Modifier.clickable {
                        onDismiss()
                    },
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))

            HorizontalDivider()

            Spacer(Modifier.height(20.dp))

            // FEATURES COMPARISON
            Text(
                text = "Изменения в тарифе",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(14.dp))

            if (addedFeatures.isEmpty() && removedFeatures.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Возможности тарифа не изменяются",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = 0.5f
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    // REMOVED FEATURES
                    if (removedFeatures.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                text = "Убирается из тарифа",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFB64B55)
                            )

                            removedFeatures.forEach { feature ->
                                Row(
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "−",
                                        color = Color(0xFFB64B55),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )

                                    Spacer(Modifier.width(9.dp))

                                    Text(
                                        text = feature,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    )
                                }
                            }
                        }
                    }

                    // ADDED FEATURES
                    if (addedFeatures.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                text = "Добавляется в тариф",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF26875E)
                            )

                            addedFeatures.forEach { feature ->
                                Row(
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "+",
                                        color = Color(0xFF26875E),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )

                                    Spacer(Modifier.width(9.dp))

                                    Text(
                                        text = feature,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // PAYMENT INFO
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "Следующее списание: ${toRuDate(oldTariffNextCharge)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "После подтверждения спишется ${newTariffDescription.price} ₽. Остаток прежнего периода не пересчитывается.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // CONFIRMATION
            Text(
                text = "Точно хотите изменить тариф?",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Нет, оставить",
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Да, изменить",
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}



@Composable
private fun TariffSubscribeDialog(
    newTariff: TariffDto,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val tariff = TariffForm.from(newTariff)
    val features = tariff.featureLines()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
        ) {

            // HEADER
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "НОВАЯ ПОДПИСКА",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = tariff.name,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "✕",
                    modifier = Modifier.clickable {
                        onDismiss()
                    },
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))

            HorizontalDivider()

            Spacer(Modifier.height(20.dp))

            // TARIFF FEATURES
            Text(
                text = "Что входит в тариф",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = 0.5f
                        )
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "✓",
                            color = Color(0xFF26875E),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            text = feature,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // PRICE INFO
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        text = "Стоимость подписки",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "${tariff.price} ₽",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(
                            text = "/ ${tariff.period.ru}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // SUBSCRIPTION INFO
            Text(
                text = "После оформления подписка будет активирована. Стоимость будет списываться согласно выбранному периоду.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )

            Spacer(Modifier.height(22.dp))

            // CONFIRMATION
            Text(
                text = "Хотите оформить подписку?",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Нет, отменить",
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Оформить",
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}


// --------------------------------------------------
// COMPARISON ROW
// --------------------------------------------------

@Composable
private fun ComparisonRow(
    title: String,
    oldValue: String,
    newValue: String
) {
    Column {
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = "$oldValue → $newValue",
                color = Color(0xFF26875E),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
    }
}
