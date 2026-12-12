package com.salesclient.payamesh

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import android.icu.util.Calendar
import android.icu.util.ULocale
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val orange = Color(0xFFFF6706)
private val deepOrange = Color(0xFFE92E00)
private val headerRed = Color(0xFFF04A24)
private val accountGreen = Color(0xFF5CCB78)
private val ink = Color(0xFF111111)
private val font = FontFamily(Font(R.font.vazirmatn_bold, FontWeight.Bold), Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold))
private val tabs = listOf("صفحه اصلی", "فروشگاه", "سفارش‌ها", "چک‌ها", "پیشنهادهای ویژه", "پیام‌ها")
private val tabIcons = listOf("home", "store", "cart", "cheque", "offer", "message")

@Composable
fun SalesHomeScreen(repository: SalesAuthRepository, onSessionExpired: () -> Unit) {
    var selected by remember { mutableIntStateOf(0) }
    var cartCount by remember { mutableIntStateOf(repository.cartCount()) }
    var cartOpen by remember { mutableStateOf(false) }
    var cartRevision by remember { mutableIntStateOf(0) }
    var selectedOrder by remember { mutableStateOf<JSONObject?>(null) }
    var orderChatOpen by remember { mutableStateOf(false) }
    if (cartOpen) BackHandler { cartOpen = false }
    else if (selected == 2 && orderChatOpen) BackHandler { orderChatOpen = false }
    else if (selected == 2 && selectedOrder != null) BackHandler { selectedOrder = null }
    Box(Modifier.fillMaxSize().background(Color(0xFFF9F9FA))) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().background(headerRed)) {
                Box(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                        AccountHeaderIcon()
                        Spacer(Modifier.width(7.dp))
                        HeaderIcon("bell", badge = "")
                        Spacer(Modifier.width(7.dp))
                        Box(Modifier.clickable { cartOpen = true }) {
                            HeaderIcon("cart", badge = when {
                                cartCount <= 0 -> ""
                                cartCount > 99 -> "99+"
                                else -> cartCount.toString()
                            })
                        }
                    }
                    Image(
                        painterResource(R.drawable.logo),
                        "StarTech Automotive Parts",
                        Modifier.align(Alignment.CenterEnd).fillMaxWidth(.28f).height(36.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(52.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(Color(0xFFF9F9FA)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(when {
                        cartOpen -> "سبد خرید"
                        selected == 2 && orderChatOpen -> "چت سفارش"
                        selected == 2 && selectedOrder != null -> "جزئیات سفارش"
                        else -> tabs[selected]
                    }, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ink)
                    if (selected == 2 && selectedOrder != null && !cartOpen) {
                        Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(32.dp)
                            .clickable { if (orderChatOpen) orderChatOpen = false else selectedOrder = null },
                            contentAlignment = Alignment.Center) {
                            LineIcon("back", ink, Modifier.size(22.dp))
                        }
                    }
                }
            }
            if (cartOpen) {
                CartPage(repository, cartRevision, Modifier.weight(1f), onBack = { cartOpen = false }, onSessionExpired = onSessionExpired) {
                    cartCount = repository.cartCount()
                    cartRevision++
                }
            } else if (selected == 1) {
                ShopPage(repository, Modifier.weight(1f)) { cartCount = repository.cartCount(); cartRevision++ }
            } else if (selected == 2) {
                OrdersPage(repository, Modifier.weight(1f), selectedOrder, orderChatOpen,
                    onSelectOrder = { selectedOrder = it },
                    onOpenChat = { orderChatOpen = true },
                    onCloseChat = { orderChatOpen = false },
                    onOpenCart = { cartCount = repository.cartCount(); cartRevision++; cartOpen = true },
                    onSessionExpired = onSessionExpired)
            } else if (selected == 3) {
                ChequesPage(repository, Modifier.weight(1f), onSessionExpired)
            } else {
                Spacer(Modifier.weight(1f))
            }
            Row(
                Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(Color.White, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .navigationBarsPadding()
                    .padding(start = 5.dp, end = 5.dp, top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (cartCount > 0) {
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                            .clickable { cartOpen = true }.padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LineIcon("checkout", Color(0xFFE61E2A), Modifier.size(29.dp))
                        Spacer(Modifier.height(5.dp))
                        Text("تکمیل سفارش", fontFamily = font, fontWeight = FontWeight.Bold,
                            fontSize = 9.sp, color = Color(0xFFE61E2A), maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
                tabs.indices.reversed().forEach { index ->
                    val active = selected == index
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                            .background(if (active) Color(0xFFFFEDE6) else Color.Transparent)
                            .clickable { selected = index; cartOpen = false; selectedOrder = null; orderChatOpen = false }.padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LineIcon(tabIcons[index], if (active) deepOrange else ink, Modifier.size(29.dp), active)
                        Spacer(Modifier.height(5.dp))
                        Text(tabs[index], fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 9.sp,
                            color = if (active) deepOrange else ink, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

private fun chequeStatusType(cheque: JSONObject): String = when {
    cheque.optString("bank_result") == "funded" ||
        cheque.optString("workflow_status") == "cleared" -> "وصول"
    cheque.optString("bank_result") == "bounced" ||
        cheque.optString("workflow_status") in setOf("bounced", "returned") -> "برگشتی"
    else -> "در انتظار"
}

private fun chequeStatusLabel(cheque: JSONObject): String = when (chequeStatusType(cheque)) {
    "وصول" -> "وصول شده"
    "برگشتی" -> "برگشتی"
    else -> "در انتظار بانک"
}

@Composable
private fun ChequesPage(
    repository: SalesAuthRepository,
    modifier: Modifier,
    onSessionExpired: () -> Unit,
) {
    var cheques by remember { mutableStateOf(repository.cachedRecords("cheques")) }
    var selectedFilter by remember { mutableStateOf("همه") }
    var selectedCheque by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository) {
        repository.refreshCheques().fold(
            onSuccess = {
                cheques = it
                loadError = null
            },
            onFailure = {
                if (it is SalesSessionExpiredException) onSessionExpired()
                else loadError = it.message ?: "دریافت چک‌ها ناموفق بود"
            },
        )
        loading = false
    }

    val visible = cheques
        .filter { selectedFilter == "همه" || chequeStatusType(it) == selectedFilter }
        .sortedWith(compareBy<JSONObject> { it.optString("due_on") }.thenBy { it.optInt("id") })

    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("برگشتی", "وصول", "در انتظار", "همه").forEach { filter ->
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(24.dp))
                                .background(if (selectedFilter == filter) Color(0xFFF4512A) else Color.White)
                                .border(
                                    1.dp,
                                    if (selectedFilter == filter) Color.Transparent else Color(0xFFE0E0E0),
                                    RoundedCornerShape(24.dp),
                                )
                                .clickable { selectedFilter = filter },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                filter,
                                fontFamily = font,
                                fontSize = 11.sp,
                                color = if (selectedFilter == filter) Color.White else ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        if (loadError != null) item {
            Text(
                loadError.orEmpty(),
                modifier = Modifier.fillMaxWidth(),
                fontFamily = font,
                color = deepOrange,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
        if (loading && cheques.isEmpty()) item {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = deepOrange)
            }
        }
        if (!loading && visible.isEmpty()) item { EmptyState("چکی برای نمایش وجود ندارد") }
        items(visible, key = { it.optInt("id") }) { cheque ->
            ChequeCard(cheque) { selectedCheque = cheque }
        }
    }

    selectedCheque?.let { cheque ->
        AlertDialog(
            onDismissRequest = { selectedCheque = null },
            title = { Text("جزئیات چک", fontFamily = font, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ChequeDetailRow("وضعیت", chequeStatusLabel(cheque))
                    ChequeDetailRow("مبلغ", cheque.optString("amount_text"))
                    ChequeDetailRow("شماره چک", cheque.optString("serial"))
                    ChequeDetailRow("شناسه صیادی", cheque.optString("sayad_id"))
                    ChequeDetailRow("بانک", cheque.optString("bank_name"))
                    ChequeDetailRow("سفارش", cheque.optString("order_public_code"))
                    ChequeDetailRow("تاریخ صدور", persianChequeDate(cheque.optString("issue_date")))
                    ChequeDetailRow("تاریخ دریافت", persianChequeDate(cheque.optString("received_on")))
                    ChequeDetailRow("سررسید", persianChequeDate(cheque.optString("due_on")))
                    ChequeDetailRow("توضیحات", cheque.optString("notes"))
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCheque = null }) { Text("بستن") }
            },
        )
    }
}

@Composable
private fun ChequeCard(cheque: JSONObject, onDetails: () -> Unit) {
    val status = chequeStatusType(cheque)
    val statusColor = when (status) {
        "وصول" -> Color(0xFF25845A)
        "برگشتی" -> Color(0xFFB32A2A)
        else -> Color(0xFFB65B2B)
    }
    val amount = cheque.optString("amount_text").takeIf { it.isNotBlank() }
    val serial = cheque.optString("serial").takeIf { it.isNotBlank() }
    val summary = listOfNotNull(amount, serial).joinToString(" · ")

    Column(
        Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.background(statusColor.copy(alpha = .09f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(chequeStatusLabel(cheque), fontFamily = font, fontSize = 11.sp, color = statusColor)
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(summary.ifBlank { "چک بدون شماره" }, fontFamily = font, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp, color = ink, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Text(cheque.optString("order_public_code"), fontSize = 13.sp, color = Color(0xFF999999))
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onDetails),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LineIcon("back", Color(0xFFB65B2B), Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("جزئیات", fontFamily = font, fontSize = 12.sp, color = Color(0xFFB65B2B))
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "سررسید: ${persianChequeDate(cheque.optString("due_on"))}",
                        fontFamily = font,
                        fontSize = 12.sp,
                        color = ink,
                    )
                    Text(
                        "دریافت: ${persianChequeDate(cheque.optString("received_on"))}",
                        fontFamily = font,
                        fontSize = 11.sp,
                        color = Color(0xFF999999),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChequeDetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(value, fontFamily = font, fontSize = 13.sp, color = ink)
        Text(label, fontFamily = font, fontSize = 13.sp, color = Color(0xFF777777))
    }
}

@Composable
private fun OrdersPage(repository: SalesAuthRepository, modifier: Modifier,
                       selectedOrder: JSONObject?, chatOpen: Boolean,
                       onSelectOrder: (JSONObject) -> Unit,
                       onOpenChat: () -> Unit, onCloseChat: () -> Unit,
                       onOpenCart: () -> Unit, onSessionExpired: () -> Unit) {
    var orders by remember { mutableStateOf(repository.cachedRecords("orders")) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf("همه") }
    var search by remember { mutableStateOf("") }
    var nextBeforeId by remember { mutableStateOf<Int?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var retryPage by remember { mutableIntStateOf(0) }

    LaunchedEffect(search) {
        nextBeforeId = null
        loadMoreError = null
        if (search.isNotBlank()) delay(250)
        loading = true
        val query = search
        repository.loadOrdersPage(search = query).fold(
            onSuccess = { page ->
                if (search == query) {
                    orders = (orders + page.orders).associateBy { it.optInt("id") }.values.toList()
                    nextBeforeId = page.nextBeforeId
                    loadError = null
                }
            },
            onFailure = {
                if (search == query) {
                    if (it is SalesSessionExpiredException) onSessionExpired()
                    else loadError = it.message ?: "دریافت سفارش‌ها انجام نشد"
                }
            },
        )
        loading = false
    }

    if (selectedOrder != null) {
        if (chatOpen) OrderChatPage(repository, selectedOrder.optInt("id"), selectedOrder.optString("status"),
            modifier, onSessionExpired, onCloseChat)
        else OrderDetailsPage(repository, selectedOrder, modifier, onSessionExpired, onOpenChat, onOpenCart)
        return
    }

    val visible = orders.asSequence()
        .filter { order ->
            val status = order.optString("status")
            when (selectedFilter) {
                "لغو شده" -> status == "cancelled" || status == "rejected"
                "تسویه شده" -> status == "paid" || status == "received"
                "در انتظار" -> status !in setOf("cancelled", "rejected", "received")
                else -> true
            }
        }
        .filter { order ->
            val query = search.trim()
            query.isEmpty() || order.optString("public_code").contains(query, ignoreCase = true)
        }
        .sortedByDescending { it.optString("created_at") }
        .toList()

    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("لغو شده", "تسویه شده", "در انتظار", "همه").forEach { filter ->
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(24.dp))
                            .background(if (selectedFilter == filter) Color(0xFFF4512A) else Color.White)
                            .border(1.dp, if (selectedFilter == filter) Color.Transparent else Color(0xFFE0E0E0), RoundedCornerShape(24.dp))
                            .clickable { selectedFilter = filter },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(filter, fontFamily = font, fontSize = 11.sp,
                            color = if (selectedFilter == filter) Color.White else ink, maxLines = 1)
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(26.dp))
                    .background(Color.White).border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(26.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LineIcon("search", Color(0xFF929292), Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (search.isEmpty()) Text("جستجو در سفارش‌ها...", fontFamily = font, fontSize = 13.sp,
                        color = Color(0xFF969696))
                    BasicTextField(search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(
                            color = ink, fontFamily = font, fontSize = 13.sp, textAlign = TextAlign.Right))
                }
            }
        }
        if (loading) item {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = deepOrange)
            }
        }
        if (loadError != null) item {
            Text(loadError.orEmpty(), modifier = Modifier.fillMaxWidth(), fontFamily = font,
                color = deepOrange, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        if (!loading && visible.isEmpty()) item { EmptyState("سفارشی یافت نشد") }
        items(visible, key = { it.optInt("id") }) { order ->
            OrderCard(order) { onSelectOrder(order) }
        }
        if (nextBeforeId != null) item {
            val cursor = nextBeforeId!!
            LaunchedEffect(cursor, search, retryPage) {
                if (!loadingMore && loadMoreError == null) {
                    loadingMore = true
                    val query = search
                    repository.loadOrdersPage(cursor, query).fold(
                        onSuccess = { page ->
                            if (search == query) {
                                orders = (orders + page.orders).associateBy { it.optInt("id") }.values.toList()
                                nextBeforeId = page.nextBeforeId
                                loadMoreError = null
                            }
                        },
                        onFailure = {
                            if (it is SalesSessionExpiredException) onSessionExpired()
                            else loadMoreError = it.message ?: "دریافت سفارش‌های قدیمی‌تر انجام نشد"
                        },
                    )
                    loadingMore = false
                }
            }
            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                if (loadMoreError == null) CircularProgressIndicator(modifier = Modifier.size(24.dp), color = deepOrange)
                else TextButton(onClick = { loadMoreError = null; retryPage++ }) {
                    Text("دریافت بیشتر دوباره تلاش شود", fontFamily = font, color = deepOrange)
                }
            }
        }
    }
}

@Composable
private fun OrderCard(order: JSONObject, onDetails: () -> Unit) {
    val status = order.optString("status")
    val statusColor = when (status) {
        "cancelled", "rejected", "lost" -> Color(0xFFB32A2A)
        "paid", "received" -> Color(0xFF25845A)
        else -> Color(0xFFB65B2B)
    }
    Column(
        Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(20.dp))
            .clickable(onClick = onDetails).padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(Modifier.background(statusColor.copy(alpha = .09f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)) {
                Text(orderStatusLabel(status), fontFamily = font, fontSize = 11.sp, color = statusColor)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(order.optString("public_code"), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = ink, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Text(persianOrderDate(order.optString("created_at")), fontFamily = font,
                    fontSize = 10.sp, color = Color(0xFF999999))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LineIcon("back", Color(0xFF909090), Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("جزئیات", fontFamily = font, fontSize = 12.sp, color = Color(0xFF858585))
            Spacer(Modifier.weight(1f))
            Text("−", fontSize = 18.sp, color = ink)
        }
    }
}

@Composable
private fun OrderDetailsPage(repository: SalesAuthRepository, summary: JSONObject, modifier: Modifier,
                             onSessionExpired: () -> Unit, onOpenChat: () -> Unit, onOpenCart: () -> Unit) {
    var detail by remember(summary.optInt("id")) { mutableStateOf<JSONObject?>(null) }
    var loadError by remember(summary.optInt("id")) { mutableStateOf<String?>(null) }
    var loading by remember(summary.optInt("id")) { mutableStateOf(true) }
    var reorderError by remember { mutableStateOf<String?>(null) }
    var reorderNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(summary.optInt("id")) {
        repository.orderDetails(summary.optInt("id")).fold(
            onSuccess = { detail = it; loadError = null },
            onFailure = {
                if (it is SalesSessionExpiredException) onSessionExpired()
                else loadError = it.message ?: "جزئیات سفارش دریافت نشد"
            },
        )
        loading = false
    }
    val order = detail ?: summary
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(18.dp)).padding(18.dp),
                horizontalAlignment = Alignment.End) {
                Text(order.optString("public_code"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                Text(persianOrderDate(order.optString("created_at")), fontFamily = font,
                    fontSize = 11.sp, color = Color.Gray)
                if (detail != null) {
                    Spacer(Modifier.height(10.dp))
                    val products = order.optJSONArray("items")
                    if (products != null) for (index in 0 until products.length()) {
                        val product = products.optJSONObject(index) ?: continue
                        Text("${product.optString("name")} × ${product.optInt("quantity")}",
                            modifier = Modifier.fillMaxWidth(), fontFamily = font, fontSize = 12.sp,
                            color = ink, textAlign = TextAlign.Right)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (detail == null) "—" else orderTotalLabel(order), fontFamily = font, color = ink)
                    Spacer(Modifier.weight(1f))
                    Text("مبلغ کل", fontFamily = font, fontSize = 12.sp, color = Color.Gray)
                }
            }
            if (loading) Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = deepOrange)
            }
            if (loadError != null) Text(loadError.orEmpty(), modifier = Modifier.fillMaxWidth().padding(12.dp),
                fontFamily = font, color = deepOrange, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Text("وضعیت سفارش", modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                fontFamily = font, fontSize = 17.sp, color = ink, textAlign = TextAlign.Right)
            Spacer(Modifier.height(14.dp))
            OrderStatusTimeline(order)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
                .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(18.dp)).padding(16.dp),
                horizontalAlignment = Alignment.End) {
                Text("چت با دفتر", fontFamily = font, fontSize = 15.sp, color = ink)
                Text("برای پیگیری سفارش با دفتر در ارتباط باشید...", fontFamily = font,
                    fontSize = 11.sp, color = Color.Gray, textAlign = TextAlign.Right)
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().height(43.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF4512A)).clickable(onClick = onOpenChat), contentAlignment = Alignment.Center) {
                    Text("شروع چت", fontFamily = font, color = Color.White)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(43.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFC52A), Color(0xFFFFB31A))))
            .clickable {
                if (detail == null) reorderError = "ابتدا جزئیات سفارش را دریافت کنید"
                else {
                    val result = repository.addOrderItemsToCart(order)
                    if (result.added == 0) reorderError = "محصول قابل افزودنی از این سفارش در فهرست فعلی یافت نشد"
                    else if (result.skipped > 0) reorderNotice = "${result.skipped} قلم موجود نبود یا ظرفیت سبد برای آن تکمیل شده است. سایر اقلام به سبد اضافه شدند."
                    else onOpenCart()
                }
            }, contentAlignment = Alignment.Center) {
            Text("خرید مجدد", fontFamily = font, color = ink)
        }
    }
    if (reorderError != null) AlertDialog(onDismissRequest = { reorderError = null },
        title = { Text("خرید مجدد", fontFamily = font) },
        text = { Text(reorderError.orEmpty(), fontFamily = font) },
        confirmButton = { TextButton(onClick = { reorderError = null }) { Text("باشه") } })
    if (reorderNotice != null) AlertDialog(onDismissRequest = { reorderNotice = null; onOpenCart() },
        title = { Text("خرید مجدد", fontFamily = font) },
        text = { Text(reorderNotice.orEmpty(), fontFamily = font) },
        confirmButton = { TextButton(onClick = { reorderNotice = null; onOpenCart() }) { Text("مشاهده سبد") } })
}

private fun orderTotalLabel(order: JSONObject): String {
    val items = order.optJSONArray("items") ?: return "—"
    if (items.length() == 0) return "—"
    var total = 0L
    for (index in 0 until items.length()) {
        val item = items.optJSONObject(index) ?: return "—"
        val price = englishDigitsOnly(item.optString("price_text")).toLongOrNull() ?: return "—"
        val pack = if (item.optString("unit_type") == "pack") item.optInt("pack_size", 1).coerceAtLeast(1) else 1
        total += price * pack * item.optInt("quantity", 0)
    }
    return "${String.format(Locale.US, "%,d", total)} تومان"
}

@Composable
private fun OrderStatusTimeline(order: JSONObject) {
    val events = order.optJSONArray("events")
    val history = (0 until (events?.length() ?: 0)).mapNotNull { events?.optJSONObject(it) }
    val stages = listOf(
        "ثبت سفارش" to setOf("submitted"),
        "بررسی انبار" to setOf("accepted"),
        "پرداخت" to setOf("paid"),
        "ارسال" to setOf("shipped"),
        "دریافت" to setOf("received"),
    )
    val status = order.optString("status")
    val currentStage = when (status) {
        "submitted" -> 0
        "accepted", "payment_proof_sent" -> 1
        "paid" -> 2
        "shipped", "not_received", "returned_to_origin", "lost" -> 3
        "received" -> 4
        else -> -1
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
        .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(18.dp)).padding(18.dp)) {
        stages.forEachIndexed { index, (label, statuses) ->
            val event = history.lastOrNull { it.optString("to_status") in statuses }
            val reached = event != null || index <= currentStage || (index == 0 && order.optString("created_at").isNotBlank())
            val date = event?.optString("created_at") ?: if (index == 0) order.optString("created_at") else ""
            Row(Modifier.fillMaxWidth().height(58.dp), verticalAlignment = Alignment.Top) {
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(label, fontFamily = font, fontSize = 14.sp,
                        color = if (reached) ink else Color(0xFF969696))
                    Spacer(Modifier.height(3.dp))
                    Text(if (date.isBlank()) "—" else persianOrderDateTime(date),
                        fontFamily = font, fontSize = 10.sp, color = Color(0xFF9A9A9A))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.width(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(14.dp).border(2.dp, if (reached) Color(0xFFF4512A) else Color(0xFFDCDCDC),
                        RoundedCornerShape(50)).background(if (reached) Color(0xFFF4512A) else Color.White, RoundedCornerShape(50)))
                    if (index < stages.lastIndex) Box(Modifier.width(2.dp).height(42.dp).background(Color(0xFFE0E0E0)))
                }
            }
        }
        if (status in setOf("cancelled", "rejected", "payment_proof_sent", "lost", "returned_to_origin", "not_received")) {
            Text(orderStatusLabel(status), modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                fontFamily = font, color = Color(0xFFB32A2A), textAlign = TextAlign.Right)
        }
    }
}

private fun persianOrderDateTime(raw: String): String =
    persianOrderDate(raw) + raw.substringAfter(' ', "").takeIf { it.isNotBlank() }?.let { "  ${it.take(5)}" }.orEmpty()

@Composable
private fun OrderChatPage(repository: SalesAuthRepository, orderId: Int, status: String, modifier: Modifier,
                          onSessionExpired: () -> Unit, onBack: () -> Unit) {
    var messages by remember(orderId) { mutableStateOf(emptyList<JSONObject>()) }
    var draft by remember(orderId) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val closed = status in setOf("cancelled", "rejected", "received")
    LaunchedEffect(orderId) {
        while (true) {
            repository.orderMessages(orderId).fold(
                onSuccess = { messages = it; error = null },
                onFailure = {
                    if (it is SalesSessionExpiredException) onSessionExpired()
                    else error = it.message ?: "دریافت پیام‌ها انجام نشد"
                },
            )
            delay(15_000)
        }
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        TextButton(onClick = onBack) { Text("بازگشت به سفارش", fontFamily = font, color = deepOrange) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)) {
            if (messages.isEmpty()) item { EmptyState("هنوز پیامی برای این سفارش ثبت نشده است") }
            items(messages, key = { it.optInt("id") }) { message ->
                val mine = message.optString("actor") == "sales"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(Modifier.fillMaxWidth(.82f).clip(RoundedCornerShape(15.dp))
                        .background(if (mine) Color(0xFFFFE6D9) else Color.White).padding(12.dp),
                        horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        Text(message.optString("sender_name"), fontFamily = font, fontSize = 10.sp, color = deepOrange)
                        Text(message.optString("body"), fontFamily = font, fontSize = 13.sp,
                            color = ink, textAlign = if (mine) TextAlign.Right else TextAlign.Left)
                        Text(persianOrderDateTime(message.optString("created_at")), fontFamily = font,
                            fontSize = 9.sp, color = Color.Gray)
                    }
                }
            }
        }
        if (error != null) Text(error.orEmpty(), modifier = Modifier.fillMaxWidth(), fontFamily = font,
            fontSize = 11.sp, color = deepOrange, textAlign = TextAlign.Center)
        if (closed) Text("این سفارش بسته شده است؛ ارسال پیام جدید مجاز نیست.",
            modifier = Modifier.fillMaxWidth().padding(10.dp), fontFamily = font, fontSize = 11.sp,
            color = Color.Gray, textAlign = TextAlign.Center)
        else Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            TextButton(onClick = {
                val text = draft.trim()
                if (text.isEmpty() || sending) return@TextButton
                sending = true
                scope.launch {
                    repository.sendOrderMessage(orderId, text).fold(
                        onSuccess = { message ->
                            messages = (messages + message).distinctBy { it.optInt("id") }
                            draft = ""
                            error = null
                        },
                        onFailure = {
                            if (it is SalesSessionExpiredException) onSessionExpired()
                            else error = it.message ?: "ارسال پیام انجام نشد"
                        },
                    )
                    sending = false
                }
            }, enabled = draft.isNotBlank() && !sending) {
                Text(if (sending) "..." else "ارسال", fontFamily = font, color = deepOrange)
            }
            Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color.White)
                .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(18.dp)).padding(12.dp),
                contentAlignment = Alignment.CenterEnd) {
                if (draft.isEmpty()) Text("پیام خود را بنویسید...", fontFamily = font,
                    fontSize = 12.sp, color = Color.Gray)
                BasicTextField(draft, onValueChange = { if (it.length <= 4000) draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = font, fontSize = 13.sp,
                        color = ink, textAlign = TextAlign.Right))
            }
        }
    }
}

private fun orderStatusLabel(status: String): String = when (status) {
    "submitted" -> "در انتظار"
    "accepted" -> "تأیید شده"
    "rejected" -> "رد شده"
    "cancelled" -> "لغو شده"
    "payment_proof_sent" -> "مدارک پرداخت ارسال شد"
    "paid" -> "پرداخت شده"
    "shipped" -> "ارسال شده"
    "not_received" -> "دریافت نشده"
    "returned_to_origin" -> "برگشت به مبدأ"
    "lost" -> "مفقود"
    "received" -> "دریافت شده"
    else -> status.ifBlank { "نامشخص" }
}

private fun persianOrderDate(raw: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(raw) ?: return@runCatching raw
    val calendar = Calendar.getInstance(ULocale("fa_IR@calendar=persian")).apply { time = parsed }
    "%04d/%02d/%02d".format(Locale.US, calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
}.getOrDefault(raw.substringBefore(' '))

private fun persianChequeDate(raw: String): String = runCatching {
    val value = raw.trim()
    val parsed = listOf("yyyy-MM-dd", "yyyy-MM-dd HH:mm:ss").firstNotNullOfOrNull { pattern ->
        SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(value)
    } ?: return@runCatching raw
    val calendar = Calendar.getInstance(ULocale("fa_IR@calendar=persian")).apply { time = parsed }
    val formatted = "%04d/%02d/%02d".format(
        Locale.US,
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
    formatted.map { character ->
        if (character in '0'..'9') ('۰'.code + character.code - '0'.code).toChar() else character
    }.joinToString("")
}.getOrDefault(raw)

private data class ShopCatalogEntry(
    val item: JSONObject,
    val isSeriesKit: Boolean,
) {
    val cartId: String
        get() = if (isSeriesKit) (-kotlin.math.abs(item.optInt("id"))).toString() else item.optString("id")
}

private fun containsId(array: JSONArray?, id: Int): Boolean =
    array != null && (0 until array.length()).any { array.optInt(it) == id }

private fun productMatchesModel(product: JSONObject, modelId: Int): Boolean {
    val modelIds = product.optJSONArray("car_model_ids")
    return if (modelIds != null && modelIds.length() > 0) {
        containsId(modelIds, modelId)
    } else {
        product.optInt("car_model_id") == modelId
    }
}

private fun productMatchesCategory(product: JSONObject, categoryId: Int, modelId: Int?): Boolean {
    val overrides = product.optJSONArray("car_model_categories")
    if (modelId != null && overrides != null) {
        val overrideCategoryId = (0 until overrides.length())
            .mapNotNull { overrides.optJSONObject(it) }
            .firstOrNull { it.optInt("car_model_id") == modelId }
            ?.optInt("category_id")
        if (overrideCategoryId != null && overrideCategoryId > 0) {
            return overrideCategoryId == categoryId
        }
    } else if (modelId == null && overrides != null) {
        if ((0 until overrides.length()).any {
                overrides.optJSONObject(it)?.optInt("category_id") == categoryId
            }
        ) {
            return true
        }
    }

    return product.optInt("category_id") == categoryId ||
        containsId(product.optJSONArray("category_ids"), categoryId)
}

private fun seriesMemberProducts(
    series: JSONObject,
    productsById: Map<Int, JSONObject>,
): List<JSONObject> {
    val ids = series.optJSONArray("product_ids") ?: return emptyList()
    return (0 until ids.length()).mapNotNull { productsById[ids.optInt(it)] }
}

@Composable
private fun ShopPage(repository: SalesAuthRepository, modifier: Modifier, onCartChanged: () -> Unit) {
    var displayId by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("همه") }
    var categoryId by remember { mutableStateOf<Int?>(null) }
    var selectedProduct by remember { mutableStateOf<JSONObject?>(null) }
    var selectedSeries by remember { mutableStateOf<JSONObject?>(null) }
    var factoryId by remember { mutableStateOf<Int?>(null) }
    var modelId by remember { mutableStateOf<Int?>(null) }
    var productPage by remember { mutableIntStateOf(1) }
    var filterDialog by remember { mutableStateOf(false) }
    val categories = remember { repository.cachedRecords("categories") }
    val products = remember { repository.cachedRecords("products") }
    val series = remember { repository.cachedRecords("product_series") }
    val productsById = remember(products) { products.associateBy { it.optInt("id") } }
    val factories = remember { repository.cachedRecords("factories") }
    val models = remember { repository.cachedRecords("car_models") }

    if (selectedProduct != null) {
        BackHandler { selectedProduct = null }
    } else if (selectedSeries != null) {
        BackHandler { selectedSeries = null }
    } else if (categoryId != null) {
        BackHandler { categoryId = null; productPage = 1 }
    }

    if (selectedProduct != null) {
        ProductDetails(repository, selectedProduct!!, modifier, onCartChanged) { selectedProduct = null }
        return
    }
    if (selectedSeries != null) {
        ProductSeriesDetails(
            repository = repository,
            series = selectedSeries!!,
            parts = seriesMemberProducts(selectedSeries!!, productsById),
            modifier = modifier,
            onCartChanged = onCartChanged,
            onBack = { selectedSeries = null },
            onProduct = { selectedProduct = it },
        )
        return
    }

    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().height(58.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(58.dp).shadow(2.dp, RoundedCornerShape(50)).background(Color.White, RoundedCornerShape(50))
                    .clickable { filterDialog = true },
                contentAlignment = Alignment.Center,
            ) { LineIcon("filter", Color(0xFF777777), Modifier.size(27.dp)) }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.weight(1f).height(58.dp).shadow(2.dp, RoundedCornerShape(28.dp))
                    .background(Color.White, RoundedCornerShape(28.dp)).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (displayId.isEmpty()) Text("شناسه محصول", color = Color(0xFF8A8A8A), fontFamily = font, fontSize = 16.sp)
                BasicTextField(
                    value = displayId,
                    onValueChange = { displayId = englishDigitsOnly(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                    textStyle = androidx.compose.ui.text.TextStyle(color = ink, fontFamily = font, fontSize = 16.sp, textAlign = TextAlign.Right),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("تخفیف", "جدید", "همه").forEach { filter ->
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(26.dp))
                        .background(if (selectedFilter == filter) Color(0xFFF4512A) else Color.White)
                        .clickable { selectedFilter = filter; productPage = 1 },
                    contentAlignment = Alignment.Center,
                ) { Text(filter, fontFamily = font, fontSize = 14.sp, color = if (selectedFilter == filter) Color.White else ink) }
            }
        }
        Spacer(Modifier.height(22.dp))
        if (categoryId == null && displayId.isBlank() && selectedFilter == "همه") {
            Text("دسته‌بندی‌ها", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ink)
            Spacer(Modifier.height(12.dp))
            categories.forEach { category ->
                CategoryCard(repository, category) { categoryId = category.optInt("id") }
                Spacer(Modifier.height(12.dp))
            }
            if (categories.isEmpty()) EmptyState("دسته‌بندی‌ای برای نمایش وجود ندارد")
        } else {
            if (categoryId != null) {
                Row(Modifier.fillMaxWidth().clickable { categoryId = null }, verticalAlignment = Alignment.CenterVertically) {
                    LineIcon("back", Color(0xFF777777), Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("بازگشت به دسته‌بندی‌ها", fontFamily = font, fontSize = 13.sp, color = Color(0xFF777777))
                }
                Spacer(Modifier.height(12.dp))
            }
            ProductList(
                repository = repository,
                products = products,
                series = series,
                categoryId = categoryId,
                categoryName = categories.firstOrNull { it.optInt("id") == categoryId }?.optString("name"),
                displayId = displayId,
                filter = selectedFilter,
                factoryId = factoryId,
                modelId = modelId,
                page = productPage,
                onPage = { productPage = it },
                onProduct = { selectedProduct = it },
                onSeries = { selectedSeries = it },
                onCartChanged = onCartChanged,
            )
        }
    }

    if (filterDialog) {
        AlertDialog(
            onDismissRequest = { filterDialog = false },
            title = { Text("فیلتر محصولات", fontFamily = font) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("کارخانه", fontFamily = font, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { factoryId = null }) { Text("همه کارخانه‌ها") }
                    factories.take(8).forEach { factory ->
                        TextButton(onClick = { factoryId = factory.optInt("id") }) { Text(factory.optString("name")) }
                    }
                    Text("مدل خودرو", fontFamily = font, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { modelId = null }) { Text("همه مدل‌ها") }
                    models.take(8).forEach { model ->
                        TextButton(onClick = { modelId = model.optInt("id") }) { Text(model.optString("name")) }
                    }
                    Text("دسته‌بندی", fontFamily = font, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { categoryId = null }) { Text("همه دسته‌بندی‌ها") }
                    categories.take(8).forEach { category ->
                        TextButton(onClick = { categoryId = category.optInt("id") }) { Text(category.optString("name")) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { filterDialog = false }) { Text("اعمال") } },
        )
    }
}

@Composable
private fun CategoryCard(repository: SalesAuthRepository, category: JSONObject, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon("back", Color(0xFF888888), Modifier.size(22.dp))
        Spacer(Modifier.weight(1f))
        Text(category.optString("name"), fontFamily = font, fontSize = 16.sp, color = ink, textAlign = TextAlign.Right)
        Spacer(Modifier.width(14.dp))
        CachedAssetImage(repository.cachedImage(category.optString("image")), Modifier.size(62.dp))
    }
}

@Composable
private fun ProductList(
    repository: SalesAuthRepository,
    products: List<JSONObject>,
    series: List<JSONObject>,
    categoryId: Int?,
    categoryName: String?,
    displayId: String,
    filter: String,
    factoryId: Int?,
    modelId: Int?,
    page: Int,
    onPage: (Int) -> Unit,
    onProduct: (JSONObject) -> Unit,
    onSeries: (JSONObject) -> Unit,
    onCartChanged: () -> Unit,
) {
    val callForPrice = repository.cachedResponse("products")?.optBoolean("call_for_price", false) == true
    val productsById = remember(products) { products.associateBy { it.optInt("id") } }
    val filteredProducts = products.filter { product ->
        val belongs = categoryId == null || productMatchesCategory(product, categoryId, modelId)
        val id = product.optString("visual_id").ifBlank { product.optString("id") }
        val searchMatch = displayId.isBlank() || id.contains(displayId, ignoreCase = true)
        val banner = product.optString("banner")
        val badgeMatch = filter == "همه" || (filter == "جدید" && banner == "new") || (filter == "تخفیف" && banner == "off")
        val factoryMatch = factoryId == null || product.optInt("factory_id") == factoryId
        val modelMatch = modelId == null || productMatchesModel(product, modelId)
        belongs && searchMatch && badgeMatch && factoryMatch && modelMatch
    }
    val filteredSeries = series.filter { kit ->
        val kitCategories = kit.optJSONArray("category_ids")
        val belongs = categoryId == null ||
            kit.optInt("category_id") == categoryId ||
            containsId(kitCategories, categoryId)
        val id = kit.optString("visual_id").ifBlank { kit.optString("id") }
        val searchMatch = displayId.isBlank() || id.contains(displayId, ignoreCase = true)
        val banner = kit.optString("banner")
        val badgeMatch = filter == "همه" || (filter == "جدید" && banner == "new") || (filter == "تخفیف" && banner == "off")
        val memberProducts = seriesMemberProducts(kit, productsById)
        val vehicleMatch = (factoryId == null && modelId == null) || memberProducts.any { part ->
            (factoryId == null || part.optInt("factory_id") == factoryId) &&
                (modelId == null || productMatchesModel(part, modelId))
        }
        belongs && searchMatch && badgeMatch && vehicleMatch
    }
    val filtered = (filteredProducts.map { ShopCatalogEntry(it, false) } +
        filteredSeries.map { ShopCatalogEntry(it, true) })
        .sortedWith(
            compareBy<ShopCatalogEntry> { it.item.optInt("sort_order") }
                .thenBy { it.item.optString("name") },
        )
    Text(categoryName?.takeIf { it.isNotBlank() } ?: "محصولات", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ink)
    Spacer(Modifier.height(10.dp))
    val pageSize = 5
    val pageCount = maxOf(1, (filtered.size + pageSize - 1) / pageSize)
    val safePage = page.coerceIn(1, pageCount)
    filtered.drop((safePage - 1) * pageSize).take(pageSize).forEach { entry ->
        ProductCard(
            repository = repository,
            product = entry.item,
            callForPrice = callForPrice,
            cartId = entry.cartId,
            canAdd = entry.item.optBoolean("orderable", true),
            kindLabel = if (entry.isSeriesKit) "کیت" else null,
            onProduct = { if (entry.isSeriesKit) onSeries(entry.item) else onProduct(entry.item) },
            onCartChanged = onCartChanged,
        )
        Spacer(Modifier.height(10.dp))
    }
    if (filtered.isEmpty()) EmptyState("محصولی با این مشخصات پیدا نشد")
    if (pageCount > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onPage((safePage - 1).coerceAtLeast(1)) }, enabled = safePage > 1) {
                Text("قبلی", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = if (safePage > 1) deepOrange else Color(0xFFAAAAAA))
            }
            Text("صفحه $safePage از $pageCount", fontFamily = font, fontSize = 13.sp, color = Color(0xFF777777))
            TextButton(onClick = { onPage((safePage + 1).coerceAtMost(pageCount)) }, enabled = safePage < pageCount) {
                Text("بعدی", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = if (safePage < pageCount) deepOrange else Color(0xFFAAAAAA))
            }
        }
    }
}

@Composable
private fun ProductCard(
    repository: SalesAuthRepository,
    product: JSONObject,
    callForPrice: Boolean,
    cartId: String = product.optString("id"),
    canAdd: Boolean = product.optBoolean("orderable", true),
    kindLabel: String? = null,
    onProduct: (JSONObject) -> Unit,
    onCartChanged: () -> Unit,
) {
    val badge = product.optString("banner")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(10.dp)) {
        Row(Modifier.fillMaxWidth().clickable { onProduct(product) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(82.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CachedAssetImage(repository.cachedImage(product.optString("display_image").ifBlank { product.optString("image") }), Modifier.size(76.dp))
                if (badge == "new" || badge == "off") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (badge == "new") "جدید" else "تخفیف",
                        fontFamily = font,
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.background(if (badge == "new") Color(0xFF4CAF50) else deepOrange, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(product.optString("name"), fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ink, textAlign = TextAlign.Right)
                Text("شناسه ${product.optString("visual_id").ifBlank { product.optString("id") }}", fontSize = 11.sp, color = Color(0xFF777777))
                if (kindLabel != null) {
                    Text(kindLabel, fontFamily = font, fontSize = 11.sp, color = deepOrange)
                }
                Text(packLabel(product), fontFamily = font, fontSize = 11.sp, color = Color(0xFF666666))
                Text(if (callForPrice) product.optString("price_text").ifBlank { "قیمت تماس" } else product.optString("price_text"), fontFamily = font, fontSize = 12.sp, color = deepOrange)
            }
        }
        CartQuantityControl(repository, cartId, onCartChanged, canAdd)
    }
}

@Composable
private fun ProductDetails(repository: SalesAuthRepository, product: JSONObject, modifier: Modifier, onCartChanged: () -> Unit, onBack: () -> Unit) {
    val callForPrice = repository.cachedResponse("products")?.optBoolean("call_for_price", false) == true
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.End) {
            TextButton(onClick = onBack) { Text("بازگشت به محصولات", fontFamily = font) }
            CachedAssetImage(repository.cachedImage(product.optString("display_image").ifBlank { product.optString("image") }), Modifier.fillMaxWidth().height(190.dp))
            Spacer(Modifier.height(16.dp))
            Text(product.optString("name"), fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ink)
            Text("شناسه نمایشی: ${product.optString("visual_id").ifBlank { product.optString("id") }}", fontSize = 13.sp, color = Color(0xFF777777))
            Text(packLabel(product), fontFamily = font, fontSize = 14.sp, color = Color(0xFF666666))
            Spacer(Modifier.height(10.dp))
            Text(if (callForPrice) product.optString("price_text").ifBlank { "قیمت تماس" } else product.optString("price_text"), fontFamily = font, fontSize = 18.sp, color = deepOrange)
            Spacer(Modifier.height(14.dp))
            Text(product.optString("description"), fontFamily = font, fontSize = 14.sp, color = ink, textAlign = TextAlign.Right)
        }
        CartQuantityControl(
            repository,
            product.optString("id"),
            onCartChanged,
            product.optBoolean("orderable", true),
        )
    }
}

@Composable
private fun ProductSeriesDetails(
    repository: SalesAuthRepository,
    series: JSONObject,
    parts: List<JSONObject>,
    modifier: Modifier,
    onCartChanged: () -> Unit,
    onBack: () -> Unit,
    onProduct: (JSONObject) -> Unit,
) {
    val callForPrice = repository.cachedResponse("product_series")
        ?.optBoolean("call_for_price", false) == true
    val seriesCartId = (-kotlin.math.abs(series.optInt("id"))).toString()
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.End,
        ) {
            TextButton(onClick = onBack) { Text("بازگشت به محصولات", fontFamily = font) }
            CachedAssetImage(
                repository.cachedImage(series.optString("image")),
                Modifier.fillMaxWidth().height(190.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(series.optString("name"), fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ink)
            Text(
                "شناسه نمایشی: ${series.optString("visual_id").ifBlank { series.optString("id") }}",
                fontSize = 13.sp,
                color = Color(0xFF777777),
            )
            Text(packLabel(series), fontFamily = font, fontSize = 14.sp, color = Color(0xFF666666))
            Spacer(Modifier.height(10.dp))
            Text(
                if (callForPrice) series.optString("price_text").ifBlank { "قیمت تماس" }
                else series.optString("price_text"),
                fontFamily = font,
                fontSize = 18.sp,
                color = deepOrange,
            )
            if (series.optString("description").isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(series.optString("description"), fontFamily = font, fontSize = 14.sp, color = ink, textAlign = TextAlign.Right)
            }
            Spacer(Modifier.height(18.dp))
            Text("قطعات این کیت", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ink)
            if (parts.isEmpty()) {
                EmptyState("قطعات این کیت در فهرست محصولات موجود نیست")
            } else {
                parts.forEach { part ->
                    ProductCard(
                        repository = repository,
                        product = part,
                        callForPrice = repository.cachedResponse("products")
                            ?.optBoolean("call_for_price", false) == true,
                        onProduct = onProduct,
                        onCartChanged = onCartChanged,
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        CartQuantityControl(
            repository,
            seriesCartId,
            onCartChanged,
            series.optBoolean("orderable", false),
        )
    }
}

@Composable
private fun CartQuantityControl(
    repository: SalesAuthRepository,
    productId: String,
    onCartChanged: () -> Unit,
    canAdd: Boolean = true,
) {
    var quantity by remember(productId) { mutableIntStateOf(repository.cartQuantity(productId)) }
    fun changeQuantity(next: Int) {
        repository.setCartQuantity(productId, next)
        quantity = repository.cartQuantity(productId)
        onCartChanged()
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { changeQuantity(quantity - 1) }, enabled = quantity > 0) {
                Text("−", fontFamily = font, fontSize = 25.sp, color = if (quantity > 0) deepOrange else Color.Gray)
            }
            Text(quantity.toString(), modifier = Modifier.width(54.dp), fontFamily = font, fontSize = 19.sp, color = ink, textAlign = TextAlign.Center)
            TextButton(onClick = { changeQuantity(quantity + 1) }, enabled = quantity < 99 && canAdd) {
                Text("+", fontFamily = font, fontSize = 25.sp, color = if (quantity < 99 && canAdd) deepOrange else Color.Gray)
            }
    }
}

@Composable
private fun CartPage(
    repository: SalesAuthRepository,
    revision: Int,
    modifier: Modifier,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
    onCartChanged: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submittedCode by remember { mutableStateOf<String?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val items = remember(revision) { repository.cartItems() }
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("بازگشت", fontFamily = font) }
            Spacer(Modifier.weight(1f))
            if (items.isNotEmpty()) TextButton(onClick = {
                if (submitting) return@TextButton
                submitting = true
                scope.launch {
                    repository.submitCartOrder().fold(
                        onSuccess = { submittedCode = it; onCartChanged() },
                        onFailure = {
                            if (it is SalesSessionExpiredException) onSessionExpired()
                            else submitError = it.message ?: "ارسال سفارش ناموفق بود"
                        },
                    )
                    submitting = false
                }
            }, enabled = !submitting) {
                Text(if (submitting) "در حال ارسال…" else "ارسال سفارش", fontFamily = font, color = deepOrange)
            }
            if (items.isNotEmpty()) TextButton(onClick = { confirmClear = true }, enabled = !submitting) {
                Text("پاک کردن سبد", fontFamily = font, color = deepOrange)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (items.isEmpty()) EmptyState("سبد خرید خالی است")
            items.forEach { (product, _) ->
                if (product != null) {
                    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CachedAssetImage(repository.cachedImage(product.optString("display_image").ifBlank { product.optString("image") }), Modifier.size(66.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(product.optString("name"), fontFamily = font, fontSize = 15.sp, color = ink, textAlign = TextAlign.Right)
                                Text("شناسه ${product.optString("visual_id").ifBlank { product.optString("id") }}", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                        if (!submitting) CartQuantityControl(repository, product.optString("id"), onCartChanged)
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("پاک کردن سبد خرید", fontFamily = font) },
        text = { Text("همه محصولات از سبد خرید حذف شوند؟", fontFamily = font) },
        confirmButton = { TextButton(onClick = { repository.clearCart(); onCartChanged(); confirmClear = false }) { Text("پاک کردن", color = deepOrange) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("انصراف") } },
    )
    if (submittedCode != null) AlertDialog(
        onDismissRequest = { submittedCode = null },
        title = { Text("سفارش ثبت شد", fontFamily = font) },
        text = { Text("شناسه سفارش: ${submittedCode.orEmpty()}", fontFamily = font) },
        confirmButton = { TextButton(onClick = { submittedCode = null }) { Text("باشه") } },
    )
    if (submitError != null) AlertDialog(
        onDismissRequest = { submitError = null },
        title = { Text("ارسال سفارش انجام نشد", fontFamily = font) },
        text = { Text(submitError.orEmpty(), fontFamily = font) },
        confirmButton = { TextButton(onClick = { submitError = null }) { Text("باشه") } },
    )
}

private fun packLabel(product: JSONObject): String {
    val count = product.optInt("pack_size", 0)
    return if (count > 0) "تعداد در بسته: $count عدد" else "تعداد در بسته ثبت نشده"
}

@Composable
private fun CachedAssetImage(file: File?, modifier: Modifier) {
    val bitmap = remember(file?.absolutePath) { file?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } }
    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    else Box(modifier, contentAlignment = Alignment.Center) { LineIcon("store", Color(0xFFAAAAAA), Modifier.size(30.dp)) }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        Text(message, fontFamily = font, fontSize = 13.sp, color = Color(0xFF888888), textAlign = TextAlign.Center)
    }
}

private fun englishDigitsOnly(value: String): String = buildString {
    value.forEach { character ->
        val digit = when (character) {
            in '۰'..'۹' -> character.code - '۰'.code
            in '٠'..'٩' -> character.code - '٠'.code
            else -> if (character in '0'..'9') character.code - '0'.code else -1
        }
        if (digit >= 0) append(('0'.code + digit).toChar())
    }
}

@Composable
private fun AccountHeaderIcon() {
    Box(
        Modifier.size(30.dp).background(Color.Transparent, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50)).clickable { },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(29.dp)) {
            drawCircle(accountGreen, style = Stroke(width = 2.2.dp.toPx()))
        }
        LineIcon("person", accountGreen, Modifier.size(19.dp))
    }
}

@Composable
private fun HeaderIcon(kind: String, badge: String) {
    Box(Modifier.size(30.dp)) {
        LineIcon(kind, Color.White, Modifier.size(24.dp).align(Alignment.BottomStart))
        if (badge.isNotEmpty()) Box(
            Modifier.size(if (badge.length > 2) 23.dp else 19.dp).align(Alignment.TopEnd)
                .background(Color(0xFFE61E2A), RoundedCornerShape(50))
                .border(1.5.dp, Color.White, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge, color = Color.White, fontSize = 10.sp, fontFamily = font, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        } else if (kind != "bell" && kind != "cart") Box(
            Modifier.size(9.dp)
                .align(if (kind == "bell") Alignment.TopStart else Alignment.TopEnd)
                .then(if (kind == "bell") Modifier.offset(x = 18.dp, y = 1.dp) else Modifier)
                .background(Color(0xFFE60021), RoundedCornerShape(50)),
        )
    }
}

@Composable
private fun LineIcon(kind: String, color: Color, modifier: Modifier, filled: Boolean = false) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(w*x1,h*y1), Offset(w*x2,h*y2), stroke.width, cap = StrokeCap.Round)
        fun circle(x: Float, y: Float, r: Float) = drawCircle(color, w*r, Offset(w*x,h*y), style = stroke)
        when (kind) {
            "search" -> { circle(.42f,.42f,.28f); line(.64f,.64f,.92f,.92f) }
            "back" -> { line(.72f,.2f,.42f,.5f); line(.42f,.5f,.72f,.8f) }
            "filter" -> { line(.15f,.25f,.85f,.25f); line(.15f,.5f,.85f,.5f); line(.15f,.75f,.85f,.75f); circle(.36f,.25f,.06f); circle(.68f,.5f,.06f); circle(.45f,.75f,.06f) }
            "person" -> { circle(.5f,.3f,.18f); drawArc(color, 180f, 180f, false, topLeft = Offset(w*.16f,h*.54f), size = androidx.compose.ui.geometry.Size(w*.68f,h*.4f), style = stroke) }
            "bell" -> {
                val bell = Path().apply {
                    moveTo(w * .5f, h * .16f)
                    cubicTo(w * .36f, h * .16f, w * .28f, h * .27f, w * .28f, h * .42f)
                    lineTo(w * .28f, h * .6f)
                    lineTo(w * .18f, h * .72f)
                    lineTo(w * .82f, h * .72f)
                    lineTo(w * .72f, h * .6f)
                    lineTo(w * .72f, h * .42f)
                    cubicTo(w * .72f, h * .27f, w * .64f, h * .16f, w * .5f, h * .16f)
                    close()
                }
                drawPath(bell, color, style = stroke)
                drawArc(color, 0f, 180f, false, topLeft = Offset(w * .43f, h * .69f), size = androidx.compose.ui.geometry.Size(w * .14f, h * .18f), style = stroke)
            }
            "cart" -> { line(.06f,.18f,.19f,.18f); line(.19f,.18f,.3f,.7f); line(.3f,.7f,.83f,.7f); line(.83f,.7f,.94f,.3f); line(.25f,.3f,.94f,.3f); circle(.39f,.86f,.055f); circle(.76f,.86f,.055f) }
            "home" -> { val p = Path().apply { moveTo(w*.13f,h*.45f); lineTo(w*.5f,h*.1f); lineTo(w*.87f,h*.45f); lineTo(w*.8f,h*.45f); lineTo(w*.8f,h*.9f); lineTo(w*.2f,h*.9f); lineTo(w*.2f,h*.45f); close() }; drawPath(p,color,style=if(filled) androidx.compose.ui.graphics.drawscope.Fill else stroke); if(!filled) { line(.43f,.9f,.43f,.6f); line(.43f,.6f,.57f,.6f); line(.57f,.6f,.57f,.9f) } }
            "store" -> { line(.15f,.37f,.85f,.37f); line(.2f,.37f,.2f,.9f); line(.8f,.37f,.8f,.9f); line(.2f,.9f,.8f,.9f); line(.15f,.37f,.25f,.14f); line(.25f,.14f,.75f,.14f); line(.75f,.14f,.85f,.37f); line(.5f,.14f,.5f,.37f) }
            "cheque" -> { line(.12f,.22f,.7f,.22f); line(.12f,.22f,.12f,.78f); line(.12f,.78f,.68f,.78f); line(.72f,.32f,.92f,.13f); line(.92f,.13f,.98f,.2f); line(.98f,.2f,.7f,.5f); line(.7f,.5f,.58f,.55f); line(.58f,.55f,.62f,.43f); line(.62f,.43f,.72f,.32f); line(.24f,.48f,.52f,.48f); line(.24f,.62f,.45f,.62f) }
            "checkout" -> { circle(.5f,.5f,.42f); line(.25f,.51f,.43f,.68f); line(.43f,.68f,.78f,.3f) }
            "offer" -> { circle(.5f,.5f,.39f); circle(.37f,.34f,.045f); circle(.64f,.66f,.045f); line(.34f,.71f,.67f,.29f) }
            "message" -> { line(.12f,.2f,.88f,.2f); line(.88f,.2f,.88f,.7f); line(.88f,.7f,.5f,.7f); line(.5f,.7f,.3f,.88f); line(.3f,.88f,.3f,.7f); line(.3f,.7f,.12f,.7f); line(.12f,.7f,.12f,.2f); line(.25f,.37f,.75f,.37f); line(.25f,.52f,.62f,.52f) }
        }
    }
}
