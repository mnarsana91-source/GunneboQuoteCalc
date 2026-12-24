package com.example.discountcalc

import android.content.Context
import android.content.Intent
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class PriceItem(
    val code: String,
    val name: String,
    val category: String,
    val basic: Double,
    val mrp: Double,
    val gstPercent: Double = 18.0,
    val isCustom: Boolean = false
) {
    val searchTokens: String
        get() = "$name $code $category".lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()
    val compactSearch: String
        get() = "$name $code $category".lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "")
}

data class QuoteLine(
    val id: Long,
    val product: PriceItem,
    val discountPercent: Double,
    val qty: Int
) {
    val unitBasic: Double get() = product.basic
    val discountPerUnit: Double get() = unitBasic * (discountPercent / 100.0)
    val netUnitBasic: Double get() = unitBasic - discountPerUnit
    val lineTaxableBasic: Double get() = netUnitBasic * qty
    val lineGstAmount: Double get() = lineTaxableBasic * (product.gstPercent / 100.0)
    val lineTotalInclGst: Double get() = lineTaxableBasic + lineGstAmount
}

data class SavedQuotation(
    val id: String,
    val quoteRef: String,
    val dateStr: String,
    val customerCompany: String,
    val customerName: String,
    val customerPhone: String,
    val dealerName: String,
    val deliveryWeeks: String,
    val validityDays: String,
    val extraRemarks: String,
    val lines: List<QuoteLine>
) {
    val totalNetBasic: Double get() = lines.sumOf { it.lineTaxableBasic }
    val totalGst: Double get() = lines.sumOf { it.lineGstAmount }
    val grandTotal: Double get() = lines.sumOf { it.lineTotalInclGst }
}

private const val PREFS_NAME = "discount_calc_prefs"
private const val KEY_CUSTOM_PRODUCTS = "custom_products_json"
private const val KEY_QUOTE_SEQ = "quote_seq"
private const val KEY_QUOTE_HISTORY = "quote_history_json"

private const val COMPANY_NAME = "Gunnebo India Private Limited"
private const val COMPANY_TAGLINE = "For a Safer World  •  Safe Storage Solutions"
private const val COMPANY_BRANDS = "Gunnebo  |  Steelage (Since 1932)  |  Chubbsafes  |  Hamilton"
private const val COMPANY_WEBSITE = "www.steelage.com"
private const val COMPANY_ADDRESS = "Unit No. 102, 1st Floor, Akruti SMC, LBS Marg, Khopat, Thane (W) - 400 601, Maharashtra, India."
private const val SIGNATORY_NAME = "Mitul Narsana"
private const val SIGNATORY_ROLE = "Channel Sales - Mumbai"
private const val SIGNATORY_PHONE = "+91 9987999925"
private const val SIGNATORY_EMAIL = "mitul.narsana@gunnebo.com"

fun loadAllProducts(context: Context): List<PriceItem> {
    val list = mutableListOf<PriceItem>()
    try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val customJson = prefs.getString(KEY_CUSTOM_PRODUCTS, "[]") ?: "[]"
        val cArr = JSONArray(customJson)
        for (i in 0 until cArr.length()) {
            val obj = cArr.getJSONObject(i)
            list.add(
                PriceItem(
                    code = obj.getString("code"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "Custom Item"),
                    basic = obj.getDouble("basic"),
                    mrp = obj.getDouble("mrp"),
                    gstPercent = obj.optDouble("gstPercent", 18.0),
                    isCustom = true
                )
            )
        }
    } catch (_: Exception) {}

    try {
        val jsonStr = context.assets.open("pricelist.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(jsonStr)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val basic = obj.getDouble("basic")
            val mrp = obj.getDouble("mrp")
            val derivedGst = if (basic > 0) kotlin.math.round(((mrp / basic) - 1.0) * 100.0) else 18.0
            list.add(
                PriceItem(
                    code = obj.getString("code"),
                    name = obj.getString("name"),
                    category = obj.optString("category", "Standard"),
                    basic = basic,
                    mrp = mrp,
                    gstPercent = if (derivedGst > 0) derivedGst else 18.0,
                    isCustom = false
                )
            )
        }
    } catch (_: Exception) {}
    return list
}

fun saveCustomProduct(context: Context, item: PriceItem) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = JSONArray(prefs.getString(KEY_CUSTOM_PRODUCTS, "[]") ?: "[]")
    val obj = JSONObject().apply {
        put("code", item.code)
        put("name", item.name)
        put("category", item.category)
        put("basic", item.basic)
        put("mrp", item.mrp)
        put("gstPercent", item.gstPercent)
    }
    val updated = JSONArray()
    updated.put(obj)
    for (i in 0 until existing.length()) {
        updated.put(existing.getJSONObject(i))
    }
    prefs.edit().putString(KEY_CUSTOM_PRODUCTS, updated.toString()).apply()
}

fun deleteCustomProduct(context: Context, item: PriceItem) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = JSONArray(prefs.getString(KEY_CUSTOM_PRODUCTS, "[]") ?: "[]")
    val updated = JSONArray()
    var removed = false
    for (i in 0 until existing.length()) {
        val o = existing.getJSONObject(i)
        if (!removed && o.getString("code") == item.code && o.getString("name") == item.name) {
            removed = true
        } else {
            updated.put(o)
        }
    }
    prefs.edit().putString(KEY_CUSTOM_PRODUCTS, updated.toString()).apply()
}

// ==========================================
// QUOTATION HISTORY STORAGE
// ==========================================
fun loadQuotationHistory(context: Context): List<SavedQuotation> {
    val result = mutableListOf<SavedQuotation>()
    try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_QUOTE_HISTORY, "[]") ?: "[]")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val linesArr = o.getJSONArray("lines")
            val lines = mutableListOf<QuoteLine>()
            for (j in 0 until linesArr.length()) {
                val lo = linesArr.getJSONObject(j)
                val po = lo.getJSONObject("product")
                val prod = PriceItem(
                    code = po.getString("code"),
                    name = po.getString("name"),
                    category = po.optString("category", "Standard"),
                    basic = po.getDouble("basic"),
                    mrp = po.getDouble("mrp"),
                    gstPercent = po.optDouble("gstPercent", 18.0),
                    isCustom = po.optBoolean("isCustom", false)
                )
                lines.add(
                    QuoteLine(
                        id = lo.optLong("id", System.currentTimeMillis() + j),
                        product = prod,
                        discountPercent = lo.getDouble("discountPercent"),
                        qty = lo.getInt("qty")
                    )
                )
            }
            result.add(
                SavedQuotation(
                    id = o.getString("id"),
                    quoteRef = o.getString("quoteRef"),
                    dateStr = o.getString("dateStr"),
                    customerCompany = o.getString("customerCompany"),
                    customerName = o.optString("customerName", ""),
                    customerPhone = o.optString("customerPhone", ""),
                    dealerName = o.optString("dealerName", ""),
                    deliveryWeeks = o.optString("deliveryWeeks", "2-3"),
                    validityDays = o.optString("validityDays", "15"),
                    extraRemarks = o.optString("extraRemarks", ""),
                    lines = lines
                )
            )
        }
    } catch (_: Exception) {}
    return result
}

fun upsertQuotationHistory(context: Context, quote: SavedQuotation) {
    val current = loadQuotationHistory(context).toMutableList()
    val existingIdx = current.indexOfFirst { it.id == quote.id }
    if (existingIdx >= 0) {
        current[existingIdx] = quote
    } else {
        current.add(0, quote)
    }
    val arr = JSONArray()
    for (q in current) {
        val linesArr = JSONArray()
        for (l in q.lines) {
            val po = JSONObject().apply {
                put("code", l.product.code)
                put("name", l.product.name)
                put("category", l.product.category)
                put("basic", l.product.basic)
                put("mrp", l.product.mrp)
                put("gstPercent", l.product.gstPercent)
                put("isCustom", l.product.isCustom)
            }
            val lo = JSONObject().apply {
                put("id", l.id)
                put("product", po)
                put("discountPercent", l.discountPercent)
                put("qty", l.qty)
            }
            linesArr.put(lo)
        }
        val qo = JSONObject().apply {
            put("id", q.id)
            put("quoteRef", q.quoteRef)
            put("dateStr", q.dateStr)
            put("customerCompany", q.customerCompany)
            put("customerName", q.customerName)
            put("customerPhone", q.customerPhone)
            put("dealerName", q.dealerName)
            put("deliveryWeeks", q.deliveryWeeks)
            put("validityDays", q.validityDays)
            put("extraRemarks", q.extraRemarks)
            put("lines", linesArr)
        }
        arr.put(qo)
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_QUOTE_HISTORY, arr.toString())
        .apply()
}

fun deleteQuotationFromHistory(context: Context, quoteId: String) {
    val remaining = loadQuotationHistory(context).filterNot { it.id == quoteId }
    val arr = JSONArray()
    for (q in remaining) {
        val linesArr = JSONArray()
        for (l in q.lines) {
            val po = JSONObject().apply {
                put("code", l.product.code)
                put("name", l.product.name)
                put("category", l.product.category)
                put("basic", l.product.basic)
                put("mrp", l.product.mrp)
                put("gstPercent", l.product.gstPercent)
                put("isCustom", l.product.isCustom)
            }
            linesArr.put(JSONObject().apply {
                put("id", l.id)
                put("product", po)
                put("discountPercent", l.discountPercent)
                put("qty", l.qty)
            })
        }
        arr.put(JSONObject().apply {
            put("id", q.id)
            put("quoteRef", q.quoteRef)
            put("dateStr", q.dateStr)
            put("customerCompany", q.customerCompany)
            put("customerName", q.customerName)
            put("customerPhone", q.customerPhone)
            put("dealerName", q.dealerName)
            put("deliveryWeeks", q.deliveryWeeks)
            put("validityDays", q.validityDays)
            put("extraRemarks", q.extraRemarks)
            put("lines", linesArr)
        })
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_QUOTE_HISTORY, arr.toString())
        .apply()
}

fun nextQuoteRef(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val seq = prefs.getInt(KEY_QUOTE_SEQ, 100) + 1
    prefs.edit().putInt(KEY_QUOTE_SEQ, seq).apply()
    return "GIPL/MUM/${SimpleDateFormat("yyyyMM", Locale.US).format(Date())}/$seq"
}

fun searchProducts(allItems: List<PriceItem>, query: String): List<PriceItem> {
    val trimmed = query.trim().lowercase(Locale.US)
    if (trimmed.isEmpty()) return emptyList()
    val queryTokens = trimmed.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
    val compactQuery = trimmed.replace(Regex("[^a-z0-9]+"), "")
    if (queryTokens.isEmpty() && compactQuery.isEmpty()) return emptyList()

    return allItems.filter { item ->
        val allTokensMatch = queryTokens.all { tok ->
            item.searchTokens.contains(tok) || item.compactSearch.contains(tok)
        }
        allTokensMatch || (compactQuery.length >= 2 && item.compactSearch.contains(compactQuery))
    }
}

fun formatInr(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 2
    nf.minimumFractionDigits = 0
    return "₹" + nf.format(amount)
}

fun formatPlainInr(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 2
    nf.minimumFractionDigits = 2
    return "Rs. " + nf.format(amount)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Surface(
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                ) {
                    Root()
                }
            }
        }
    }
}

// Corporate Gunnebo & Steelage Blue/White Brand Palette
private val GunneboDeepBlue = Color(0xFF003357)
private val GunneboBlue = Color(0xFF004C7C)
private val GunneboMidBlue = Color(0xFF0072B5)
private val GunneboSky = Color(0xFF0090D4)
private val GunneboIce = Color(0xFFE6F2FA)
private val GunneboMist = Color(0xFFF3F8FD)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF042238),
        primaryContainer = Color(0xFF0A3A5E),
        onPrimaryContainer = Color(0xFFE1F2FE),
        secondary = Color(0xFF0090D4),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFF103452),
        onSecondaryContainer = Color(0xFFE1F0FC),
        background = Color(0xFF071929),
        onBackground = Color(0xFFEAF3FA),
        surface = Color(0xFF071929),
        onSurface = Color(0xFFEAF3FA),
        surfaceVariant = Color(0xFF102A42),
        onSurfaceVariant = Color(0xFF93B2CC),
        surfaceContainerHighest = Color(0xFF0D253B),
        outline = Color(0xFF284B6B)
    ) else lightColorScheme(
        primary = GunneboBlue,
        onPrimary = Color.White,
        primaryContainer = GunneboIce,
        onPrimaryContainer = GunneboDeepBlue,
        secondary = GunneboSky,
        onSecondary = Color.White,
        secondaryContainer = GunneboIce,
        onSecondaryContainer = GunneboDeepBlue,
        background = GunneboMist,
        onBackground = Color(0xFF0A2239),
        surface = GunneboMist,
        onSurface = Color(0xFF0A2239),
        surfaceVariant = Color(0xFFE1EDF7),
        onSurfaceVariant = Color(0xFF45627D),
        surfaceContainerHighest = Color.White,
        outline = Color(0xFFB5CCE0)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun BrandHeaderBadge(modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "brand_pulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_alpha"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            painterResource(R.drawable.ic_logo),
            contentDescription = "Gunnebo G Logo",
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer { alpha = glowAlpha }
                .clip(RoundedCornerShape(8.dp))
        )
        Image(
            painterResource(R.drawable.ic_steelage),
            contentDescription = "Steelage Emblem",
            modifier = Modifier
                .size(30.dp)
                .graphicsLayer { alpha = glowAlpha }
        )
    }
}

@Composable
fun Root() {
    val context = LocalContext.current
    var priceList by remember { mutableStateOf(loadAllProducts(context)) }
    var quoteHistory by remember { mutableStateOf(loadQuotationHistory(context)) }

    var selectedScreen by remember { mutableStateOf(0) }
    var previousScreen by remember { mutableStateOf(0) }
    var preselectedProduct by remember { mutableStateOf<PriceItem?>(null) }
    var preselectedUseMrp by remember { mutableStateOf(false) }
    var editingQuotation by remember { mutableStateOf<SavedQuotation?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(index: Int) {
        if (index != selectedScreen) {
            previousScreen = selectedScreen
            selectedScreen = index
        }
    }

    val menuItems = listOf(
        Triple("Calculator", "Standard calculator", "∑"),
        Triple("Discount & GST", "Product lookup, discount & GST", "%"),
        Triple(
            "Make Quotation",
            if (editingQuotation != null) "Editing ${editingQuotation!!.quoteRef}" else "Create & share branded quote",
            "Q"
        ),
        Triple("Quotation History", "${quoteHistory.size} saved quotes • View & edit", "H"),
        Triple("Price List & Add Item", "${priceList.size} items • Add custom products", "₹"),
        Triple("Unit Converter", "MM, Inch, CM & Feet", "⇄")
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                // Corporate Blue Gradient Drawer Header with Gunnebo "G" & Steelage Logos
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(GunneboDeepBlue, GunneboBlue, GunneboMidBlue)
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrandHeaderBadge()
                        Column {
                            Text(
                                "Gunnebo QuoteCalc",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                "Gunnebo India • Steelage (Since 1932)",
                                fontSize = 11.sp,
                                color = Color(0xFFD6ECFA),
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$SIGNATORY_NAME • $SIGNATORY_ROLE",
                                fontSize = 11.sp,
                                color = Color(0xFF9AD5F5)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                menuItems.forEachIndexed { index, (title, subtitle, iconChar) ->
                    val isSelected = selectedScreen == index
                    val iconBg by animateColorAsState(
                        targetValue = if (isSelected) GunneboBlue else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(250),
                        label = "nav_icon_bg"
                    )
                    val iconFg by animateColorAsState(
                        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.primary,
                        animationSpec = tween(250),
                        label = "nav_icon_fg"
                    )
                    NavigationDrawerItem(
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(iconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    iconChar,
                                    color = iconFg,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        },
                        label = {
                            Column {
                                Text(
                                    title,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    subtitle,
                                    fontSize = 11.sp,
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        selected = isSelected,
                        onClick = {
                            navigateTo(index)
                            scope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Corporate Blue Top App Bar
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(GunneboDeepBlue, GunneboBlue, GunneboMidBlue)
                        )
                    )
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        shape = RoundedCornerShape(10.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White
                        )
                    ) {
                        Text("☰", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Image(
                        painterResource(R.drawable.ic_logo),
                        contentDescription = "Gunnebo G Logo",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = menuItems[selectedScreen].first,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 })
                            },
                            label = "top_bar_title"
                        ) { title ->
                            Text(
                                title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            "Gunnebo India • Steelage",
                            fontSize = 10.sp,
                            color = Color(0xFFBBE3FA),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Image(
                        painterResource(R.drawable.ic_steelage),
                        contentDescription = "Steelage Badge",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            // Thin Sky-Blue Accent Line below App Bar
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(GunneboSky, Color(0xFF56CCF2), GunneboSky)
                        )
                    )
            )

            // Smooth Animated Screen Transitions
            AnimatedContent(
                targetState = selectedScreen,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState >= initialState
                    val enterOffset: (Int) -> Int = { if (forward) it / 8 else -it / 8 }
                    val exitOffset: (Int) -> Int = { if (forward) -it / 10 else it / 10 }
                    (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(280, easing = FastOutSlowInEasing), enterOffset)) togetherWith
                        (fadeOut(tween(180)) +
                            slideOutHorizontally(tween(200), exitOffset))
                },
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    0 -> CalcScreen()
                    1 -> DiscountScreen(
                        priceList = priceList,
                        externalProduct = preselectedProduct,
                        externalUseMrp = preselectedUseMrp,
                        onExternalConsumed = { preselectedProduct = null }
                    )
                    2 -> QuotationScreen(
                        priceList = priceList,
                        editingQuote = editingQuotation,
                        onClearEditing = { editingQuotation = null },
                        onQuotationSaved = { saved ->
                            upsertQuotationHistory(context, saved)
                            quoteHistory = loadQuotationHistory(context)
                        }
                    )
                    3 -> QuotationHistoryScreen(
                        history = quoteHistory,
                        onEditQuote = { quote ->
                            editingQuotation = quote
                            navigateTo(2)
                        },
                        onDeleteQuote = { quoteId ->
                            deleteQuotationFromHistory(context, quoteId)
                            if (editingQuotation?.id == quoteId) {
                                editingQuotation = null
                            }
                            quoteHistory = loadQuotationHistory(context)
                        }
                    )
                    4 -> PriceListAndAddScreen(
                        priceList = priceList,
                        onProductAdded = { newItem ->
                            saveCustomProduct(context, newItem)
                            priceList = loadAllProducts(context)
                        },
                        onProductDeleted = { item ->
                            deleteCustomProduct(context, item)
                            priceList = loadAllProducts(context)
                        },
                        onSelectForCalc = { item, useMrp ->
                            preselectedProduct = item
                            preselectedUseMrp = useMrp
                            navigateTo(1)
                        }
                    )
                    5 -> UnitConverterScreen()
                }
            }
        }
    }
}

fun f2(x: Double): String =
    String.format(Locale.US, "%.2f", x).trimEnd('0').trimEnd('.').let { if (it == "-0" || it.isEmpty()) "0" else it }

fun fmtNum(x: Double): String =
    String.format(Locale.US, "%.6f", x).trimEnd('0').trimEnd('.').let { if (it == "-0" || it.isEmpty()) "0" else it }

fun solve(a: Map<Char, Double>): Map<Char, Double>? {
    var o = a['O']; var p = a['P']; var f = a['F']; var d = a['D']
    when {
        o != null && p != null -> { d = o * p / 100; f = o - d }
        o != null && f != null -> { d = o - f; p = if (o != 0.0) d / o * 100 else return null }
        o != null && d != null -> { f = o - d; p = if (o != 0.0) d / o * 100 else return null }
        p != null && f != null -> { if (p >= 100) return null; o = f / (1 - p / 100); d = o - f }
        p != null && d != null -> { if (p <= 0) return null; o = d / (p / 100); f = o - d }
        else -> { o = f!! + d!!; p = if (o != 0.0) d / o * 100 else return null }
    }
    val res = mapOf('O' to o!!, 'P' to p!!, 'F' to f!!, 'D' to d!!)
    val ok = res.values.all { it.isFinite() && it >= -1e-9 } && res['P']!! <= 100.0001 && res['F']!! <= res['O']!! + 1e-9
    return if (ok) res else null
}

// ==========================================
// 1. DISCOUNT & GST CALCULATOR SCREEN
// ==========================================
@Composable
fun DiscountScreen(
    priceList: List<PriceItem>,
    externalProduct: PriceItem? = null,
    externalUseMrp: Boolean = false,
    onExternalConsumed: () -> Unit = {}
) {
    val keys = listOf('O', 'P', 'F', 'D')
    val names = mapOf(
        'O' to "Original amount",
        'P' to "Discount %",
        'F' to "Net amount (after discount)",
        'D' to "Discount amount"
    )
    var texts by remember { mutableStateOf(keys.associateWith { "" }) }
    var anchors by remember { mutableStateOf(listOf<Char>()) }
    var gstPercent by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<PriceItem?>(null) }
    var useMrpPrice by remember { mutableStateOf(false) }

    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    fun update(k: Char, t: String) {
        val m = texts.toMutableMap()
        m[k] = t
        var a = anchors - k
        if (t.isNotEmpty()) a = (a + k).takeLast(2)
        msg = ""
        val others = keys.filter { it !in a }
        if (a.size == 2) {
            val vals = a.associateWith { m[it]!!.toDoubleOrNull() }
            val ready = vals.values.none { it == null }
            val r = if (ready) solve(vals.mapValues { it.value!! }) else null
            if (r == null) {
                others.forEach { m[it] = "" }
                if (ready) msg = "These values don’t work together. The net amount can’t be higher than the original, and the discount can’t be over 100%."
            } else {
                others.forEach { m[it] = f2(r[it]!!) }
            }
        } else {
            others.forEach { m[it] = "" }
        }
        texts = m
        anchors = a
    }

    fun applyProductPrice(item: PriceItem, useMrp: Boolean) {
        selectedProduct = item
        useMrpPrice = useMrp
        searchQuery = item.name
        dropdownExpanded = false
        val chosenAmount = if (useMrp) item.mrp else item.basic
        update('O', f2(chosenAmount))
        gstPercent = if (useMrp) "" else f2(item.gstPercent)
    }

    LaunchedEffect(externalProduct, externalUseMrp) {
        if (externalProduct != null) {
            applyProductPrice(externalProduct, externalUseMrp)
            onExternalConsumed()
        }
    }

    val matchingProducts = remember(searchQuery, priceList) {
        searchProducts(priceList, searchQuery).take(30)
    }

    val netVal = texts['F']?.toDoubleOrNull()
    val gstRate = gstPercent.toDoubleOrNull() ?: 0.0
    val gstAmt = if (netVal != null && gstPercent.isNotEmpty()) netVal * gstRate / 100.0 else 0.0
    val grandTotal = if (netVal != null) netVal + gstAmt else null
    val hasValidResult = keys.all { texts[it]!!.isNotEmpty() } && msg.isEmpty() && grandTotal != null

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Product from Price List", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        dropdownExpanded = it.trim().isNotEmpty()
                        if (selectedProduct != null && it != selectedProduct!!.name) {
                            selectedProduct = null
                        }
                    },
                    label = { Text("Search name, model, size or code...") },
                    placeholder = { Text("e.g. Cobra 94 KL, Hallmark 276, SDL 75") },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedProduct = null
                                dropdownExpanded = false
                            }) { Text("✕") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = dropdownExpanded && searchQuery.trim().isNotEmpty(),
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    ) {
                        if (matchingProducts.isEmpty()) {
                            Text(
                                "No matching product found",
                                modifier = Modifier.padding(12.dp),
                                color = sub,
                                fontSize = 13.sp
                            )
                        } else {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                matchingProducts.forEachIndexed { idx, item ->
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { applyProductPrice(item, useMrpPrice) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                item.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (item.isCustom) {
                                                Text(
                                                    "CUSTOM",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        Text(
                                            "${item.code} • ${item.category}",
                                            fontSize = 11.sp,
                                            color = sub,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Basic: ${formatInr(item.basic)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "Incl.: ${formatInr(item.mrp)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    if (idx < matchingProducts.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !useMrpPrice,
                        onClick = {
                            useMrpPrice = false
                            selectedProduct?.let { applyProductPrice(it, false) }
                        },
                        label = {
                            val labelTxt = selectedProduct?.let { "Basic (${formatInr(it.basic)})" } ?: "Basic Price"
                            Text(labelTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = useMrpPrice,
                        onClick = {
                            useMrpPrice = true
                            selectedProduct?.let { applyProductPrice(it, true) }
                        },
                        label = {
                            val labelTxt = selectedProduct?.let { "Inclusive (${formatInr(it.mrp)})" } ?: "Inclusive (MRP)"
                            Text(labelTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        val animatedTotal by animateFloatAsState(
            targetValue = (grandTotal ?: 0.0).toFloat(),
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            label = "grand_total_anim"
        )
        AnimatedVisibility(
            visible = hasValidResult,
            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(tween(240)) + scaleIn(initialScale = 0.94f),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150)) + scaleOut(targetScale = 0.96f)
        ) {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(GunneboDeepBlue, GunneboBlue, GunneboMidBlue))
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (gstPercent.isNotEmpty() && gstRate > 0) "Final Payable (Incl. ${f2(gstRate)}% GST)"
                            else if (useMrpPrice && selectedProduct != null) "Final Payable (MRP Inclusive)"
                            else "Final Payable",
                            color = Color(0xFFCDE9FB),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            formatInr(animatedTotal.toDouble()),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Saved: ${texts['D']} (${texts['P']}%)",
                                color = Color(0xFF7DD3FC),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            if (gstPercent.isNotEmpty() && gstRate > 0) {
                                Text(
                                    "GST: +${f2(gstAmt)}",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Text("Enter any two discount values, plus optional GST %.", color = sub, fontSize = 13.sp)

        keys.forEach { k ->
            val computed = k !in anchors && texts[k]!!.isNotEmpty()
            val suffix: (@Composable () -> Unit)? = if (k == 'P') { { Text("%") } } else null
            val note: (@Composable () -> Unit)? = if (computed) { { Text("Calculated automatically") } } else null
            OutlinedTextField(
                value = texts[k]!!,
                onValueChange = { update(k, it.filter { c -> c.isDigit() || c == '.' }) },
                label = { Text(names[k]!!) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                suffix = suffix,
                supportingText = note,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = if (computed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                )
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 4.dp))

        Text("GST Details", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = gstPercent,
                onValueChange = { gstPercent = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("GST %") },
                suffix = { Text("%") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            OutlinedTextField(
                value = if (netVal != null && gstPercent.isNotEmpty()) f2(gstAmt) else "",
                onValueChange = {},
                readOnly = true,
                label = { Text("GST Amount") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = if (gstPercent.isNotEmpty() && netVal != null)
                        MaterialTheme.colorScheme.secondary
                    else
                        MaterialTheme.colorScheme.outline
                )
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("5", "12", "18", "28").forEach { slab ->
                FilterChip(
                    selected = gstPercent == slab,
                    onClick = { gstPercent = if (gstPercent == slab) "" else slab },
                    label = { Text("$slab%") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)

        OutlinedButton(
            onClick = {
                texts = keys.associateWith { "" }
                anchors = emptyList()
                gstPercent = ""
                searchQuery = ""
                selectedProduct = null
                dropdownExpanded = false
                msg = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Clear all")
        }
    }
}

// ==========================================
// 2. QUOTATION GENERATOR SCREEN (CREATE + EDIT)
// ==========================================
@Composable
fun QuotationScreen(
    priceList: List<PriceItem>,
    editingQuote: SavedQuotation? = null,
    onClearEditing: () -> Unit = {},
    onQuotationSaved: (SavedQuotation) -> Unit = {}
) {
    val context = LocalContext.current
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    var activeQuoteId by remember { mutableStateOf<String?>(null) }
    var activeQuoteRef by remember { mutableStateOf<String?>(null) }

    var customerName by remember { mutableStateOf("") }
    var customerCompany by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var dealerName by remember { mutableStateOf("") }
    var deliveryWeeks by remember { mutableStateOf("2-3") }
    var validityDays by remember { mutableStateOf("15") }
    var extraRemarks by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<PriceItem?>(null) }
    var discountInput by remember { mutableStateOf("0") }
    var qtyInput by remember { mutableStateOf("1") }

    var quoteLines by remember { mutableStateOf(listOf<QuoteLine>()) }

    // Inline line editor state
    var editingLineId by remember { mutableStateOf<Long?>(null) }
    var editLineDisc by remember { mutableStateOf("") }
    var editLineQty by remember { mutableStateOf("") }

    LaunchedEffect(editingQuote) {
        if (editingQuote != null) {
            activeQuoteId = editingQuote.id
            activeQuoteRef = editingQuote.quoteRef
            customerCompany = editingQuote.customerCompany
            customerName = editingQuote.customerName
            customerPhone = editingQuote.customerPhone
            dealerName = editingQuote.dealerName
            deliveryWeeks = editingQuote.deliveryWeeks
            validityDays = editingQuote.validityDays
            extraRemarks = editingQuote.extraRemarks
            quoteLines = editingQuote.lines
            editingLineId = null
        }
    }

    val matchingProducts = remember(searchQuery, priceList) {
        searchProducts(priceList, searchQuery).take(25)
    }

    val totalNetBasic = quoteLines.sumOf { it.lineTaxableBasic }
    val totalGstAmt = quoteLines.sumOf { it.lineGstAmount }
    val grandTotalInclGst = quoteLines.sumOf { it.lineTotalInclGst }

    fun buildCurrentSavedQuotation(): SavedQuotation {
        val dateStr = SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(Date())
        val id = activeQuoteId ?: "Q_${System.currentTimeMillis()}".also { activeQuoteId = it }
        val ref = activeQuoteRef ?: nextQuoteRef(context).also { activeQuoteRef = it }
        return SavedQuotation(
            id = id,
            quoteRef = ref,
            dateStr = dateStr,
            customerCompany = customerCompany.trim().ifBlank { "Valued Customer" },
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            dealerName = dealerName.trim(),
            deliveryWeeks = deliveryWeeks.trim().ifBlank { "2-3" },
            validityDays = validityDays.trim().ifBlank { "15" },
            extraRemarks = extraRemarks.trim(),
            lines = quoteLines
        )
    }

    fun resetToNewQuote() {
        activeQuoteId = null
        activeQuoteRef = null
        customerCompany = ""
        customerName = ""
        customerPhone = ""
        dealerName = ""
        deliveryWeeks = "2-3"
        validityDays = "15"
        extraRemarks = ""
        quoteLines = emptyList()
        selectedProduct = null
        searchQuery = ""
        discountInput = "0"
        qtyInput = "1"
        editingLineId = null
        onClearEditing()
    }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editing Banner if loaded from History
        AnimatedVisibility(
            visible = activeQuoteRef != null,
            enter = expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
        ) {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, GunneboSky.copy(alpha = 0.5f))
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Active Quote: ${activeQuoteRef ?: ""}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Changes update this saved quotation", fontSize = 11.sp, color = sub)
                    }
                    OutlinedButton(
                        onClick = { resetToNewQuote() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ New Quote", fontSize = 12.sp)
                    }
                }
            }
        }

        // Corporate Blue & White Letterhead Preview Card with Gunnebo "G" & Steelage Logos
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(GunneboDeepBlue, GunneboBlue, GunneboMidBlue)
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Image(
                                    painterResource(R.drawable.ic_logo),
                                    contentDescription = "Gunnebo G Logo",
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column {
                                    Text(
                                        COMPANY_NAME.uppercase(Locale.US),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp
                                    )
                                    Text(
                                        COMPANY_TAGLINE,
                                        color = Color(0xFFBBE3FA),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    painterResource(R.drawable.ic_steelage),
                                    contentDescription = "Steelage Emblem",
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    "STEELAGE",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                        Text(
                            COMPANY_ADDRESS,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(GunneboSky)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "OFFICIAL A4 BLUE & WHITE PDF",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GunneboBlue
                    )
                    Surface(
                        color = GunneboIce,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            "✓ Genuine Quote",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = GunneboDeepBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Customer & Dealer Details Card
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Customer & Channel Partner Details", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                OutlinedTextField(
                    value = customerCompany,
                    onValueChange = { customerCompany = it },
                    label = { Text("Customer / Bank / Jeweller Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Kind Attn (Contact)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Phone / Location") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dealerName,
                    onValueChange = { dealerName = it },
                    label = { Text("Authorized Channel Partner (Dealer Name) *") },
                    placeholder = { Text("e.g. Turbo Lights / New Tara Enterprises") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Add Product to Quotation Card
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Item to Quotation", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        dropdownExpanded = it.trim().isNotEmpty()
                        if (selectedProduct != null && it != selectedProduct!!.name) {
                            selectedProduct = null
                        }
                    },
                    label = { Text("Search Product (Name, Code, Model)...") },
                    placeholder = { Text("Type e.g. Cobra 94, Hallmark 276, SDL") },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedProduct = null
                                dropdownExpanded = false
                            }) { Text("✕") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = dropdownExpanded && searchQuery.trim().isNotEmpty(),
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    ) {
                        if (matchingProducts.isEmpty()) {
                            Text("No matching product found", Modifier.padding(12.dp), color = sub, fontSize = 13.sp)
                        } else {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                matchingProducts.forEachIndexed { idx, item ->
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedProduct = item
                                                searchQuery = item.name
                                                dropdownExpanded = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                    ) {
                                        Text(item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(
                                            "${item.code} • Basic: ${formatInr(item.basic)} | Incl (${f2(item.gstPercent)}%): ${formatInr(item.mrp)}",
                                            fontSize = 11.sp,
                                            color = sub
                                        )
                                    }
                                    if (idx < matchingProducts.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Auto-filled net preview (without showing Unit Basic / Disc% on output quote)
                AnimatedVisibility(
                    visible = selectedProduct != null,
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(130))
                ) {
                    selectedProduct?.let { prod ->
                        val disc = discountInput.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                        val qty = qtyInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val previewLine = QuoteLine(0L, prod, disc, qty)

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GunneboSky.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Code: ${prod.code} • GST: ${f2(prod.gstPercent)}%", fontSize = 11.sp, color = sub)
                                Text(
                                    "Net Amount (Excl. GST): ${formatInr(previewLine.lineTaxableBasic)}  |  Final (Incl. GST): ${formatInr(previewLine.lineTotalInclGst)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Discount % (Internal)") },
                        suffix = { Text("%") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Qty") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                Button(
                    onClick = {
                        val prod = selectedProduct
                        if (prod == null) {
                            Toast.makeText(context, "Please select a product from the dropdown first", Toast.LENGTH_SHORT).show()
                        } else {
                            val disc = discountInput.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                            val qty = (qtyInput.toIntOrNull() ?: 1).coerceAtLeast(1)
                            quoteLines = quoteLines + QuoteLine(
                                id = System.currentTimeMillis(),
                                product = prod,
                                discountPercent = disc,
                                qty = qty
                            )
                            selectedProduct = null
                            searchQuery = ""
                            discountInput = "0"
                            qtyInput = "1"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Add Item to Quote", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Line Items List (Clean format: Net Basic, GST, Final Total — with inline Edit button)
        AnimatedVisibility(
            visible = quoteLines.isNotEmpty(),
            enter = expandVertically(tween(260)) + fadeIn(tween(240)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quotation Items", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Surface(
                        color = GunneboBlue,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        AnimatedContent(
                            targetState = quoteLines.size,
                            transitionSpec = { (scaleIn(tween(180)) + fadeIn()) togetherWith fadeOut(tween(120)) },
                            label = "item_count_badge"
                        ) { count ->
                            Text(
                                "$count",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                quoteLines.forEachIndexed { idx, line ->
                    val isEditingThisLine = editingLineId == line.id
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        border = BorderStroke(
                            1.dp,
                            if (isEditingThisLine) GunneboSky else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${idx + 1}. ${line.product.name}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    TextButton(
                                        onClick = {
                                            if (isEditingThisLine) {
                                                editingLineId = null
                                            } else {
                                                editingLineId = line.id
                                                editLineDisc = f2(line.discountPercent)
                                                editLineQty = line.qty.toString()
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text(if (isEditingThisLine) "Cancel" else "Edit", fontSize = 12.sp)
                                    }
                                    TextButton(
                                        onClick = {
                                            quoteLines = quoteLines.filterNot { it.id == line.id }
                                            if (isEditingThisLine) editingLineId = null
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = isEditingThisLine,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + expandVertically(tween(200))) togetherWith
                                        (fadeOut(tween(140)) + shrinkVertically(tween(160)))
                                },
                                label = "line_edit_mode"
                            ) { editing ->
                                if (editing) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = editLineDisc,
                                            onValueChange = { editLineDisc = it.filter { c -> c.isDigit() || c == '.' } },
                                            label = { Text("Disc %") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                        )
                                        OutlinedTextField(
                                            value = editLineQty,
                                            onValueChange = { editLineQty = it.filter { c -> c.isDigit() } },
                                            label = { Text("Qty") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                        )
                                        Button(
                                            onClick = {
                                                val newDisc = editLineDisc.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: line.discountPercent
                                                val newQty = (editLineQty.toIntOrNull() ?: line.qty).coerceAtLeast(1)
                                                quoteLines = quoteLines.map {
                                                    if (it.id == line.id) it.copy(discountPercent = newDisc, qty = newQty) else it
                                                }
                                                editingLineId = null
                                            }
                                        ) {
                                            Text("Update")
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "Code: ${line.product.code}  •  Qty: ${line.qty}",
                                            fontSize = 12.sp,
                                            color = sub
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                "Net Basic: ${formatInr(line.lineTaxableBasic)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "GST (${f2(line.product.gstPercent)}%): +${formatInr(line.lineGstAmount)}",
                                                fontSize = 12.sp,
                                                color = sub
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            Text(
                                                "Final Amount: ${formatInr(line.lineTotalInclGst)}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Corporate Blue & White Quotation Summary Card (Only Net Basic, Total GST, and Final Amount)
                val animatedQuoteGrand by animateFloatAsState(
                    targetValue = grandTotalInclGst.toFloat(),
                    animationSpec = tween(360, easing = FastOutSlowInEasing),
                    label = "quote_grand_anim"
                )
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    border = BorderStroke(1.5.dp, GunneboBlue)
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Quotation Summary", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Total (Excl. GST):", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(formatInr(totalNetBasic), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total GST:", color = sub, fontSize = 13.sp)
                                Text("+ ${formatInr(totalGstAmt)}", fontSize = 13.sp)
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(listOf(GunneboDeepBlue, GunneboBlue))
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Final Amount (Incl. GST):", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color.White)
                                    Text(
                                        formatInr(animatedQuoteGrand.toDouble()),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    amountToIndianWords(grandTotalInclGst),
                                    fontSize = 10.sp,
                                    color = Color(0xFFBBE3FA),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Delivery Schedule & Commercial Terms Card
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Delivery Schedule & Terms", fontWeight = FontWeight.Bold, fontSize = 15.sp)

                        Text("Select Delivery Schedule (Weeks):", fontSize = 12.sp, color = sub)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("1-2", "2-3", "3-4", "4-6").forEach { wk ->
                                FilterChip(
                                    selected = deliveryWeeks == wk,
                                    onClick = { deliveryWeeks = wk },
                                    label = { Text("$wk Wks", fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = deliveryWeeks,
                                onValueChange = { deliveryWeeks = it },
                                label = { Text("Delivery (Weeks)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = validityDays,
                                onValueChange = { validityDays = it.filter { c -> c.isDigit() } },
                                label = { Text("Validity (Days)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }

                        OutlinedTextField(
                            value = extraRemarks,
                            onValueChange = { extraRemarks = it },
                            label = { Text("Additional Note (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GunneboSky.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Standard Terms Included on Quote:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(
                                    "• Billing: Through our Authorized Channel Partner${if (dealerName.isNotBlank()) " — ${dealerName.trim()}" else " (Enter dealer name above)"}.",
                                    fontSize = 11.sp
                                )
                                Text("• Delivery Charges: Free for Ground Floor; any additional floor or mezzanine floor delivery charges will be extra.", fontSize = 11.sp)
                                Text("• Payment Terms: 100% Advance.", fontSize = 11.sp)
                                Text("• Delivery Schedule: ${deliveryWeeks.ifBlank { "2-3" }} Weeks from receipt of technically & commercially clear PO and advance.", fontSize = 11.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("Signatory: $SIGNATORY_NAME | $SIGNATORY_ROLE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                Text("Mob: $SIGNATORY_PHONE | Email: $SIGNATORY_EMAIL", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // Save to History Button
                OutlinedButton(
                    onClick = {
                        val saved = buildCurrentSavedQuotation()
                        onQuotationSaved(saved)
                        Toast.makeText(context, "Saved to Quotation History (${saved.quoteRef})", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Quotation to History", fontWeight = FontWeight.SemiBold)
                }

                // Generate, Preview & Share Actions (Auto-saves to History)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val saved = buildCurrentSavedQuotation()
                            onQuotationSaved(saved)
                            generateAndShareQuotationPdf(context, saved, previewOnly = false)
                        },
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Text("Share PDF", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val saved = buildCurrentSavedQuotation()
                            onQuotationSaved(saved)
                            generateAndShareQuotationPdf(context, saved, previewOnly = true)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Preview PDF", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            val saved = buildCurrentSavedQuotation()
                            onQuotationSaved(saved)
                            val textSummary = buildTextQuotation(saved)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, textSummary)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Quotation Text"))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text("Text", fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedButton(
                    onClick = { resetToNewQuote() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start Fresh Quotation")
                }
            }
        }
    }
}

// ==========================================
// 3. QUOTATION HISTORY SCREEN
// ==========================================
@Composable
fun QuotationHistoryScreen(
    history: List<SavedQuotation>,
    onEditQuote: (SavedQuotation) -> Unit,
    onDeleteQuote: (String) -> Unit
) {
    val context = LocalContext.current
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(searchQuery, history) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) history
        else history.filter {
            it.customerCompany.lowercase(Locale.US).contains(q) ||
                it.customerName.lowercase(Locale.US).contains(q) ||
                it.quoteRef.lowercase(Locale.US).contains(q) ||
                it.dealerName.lowercase(Locale.US).contains(q) ||
                it.lines.any { l -> l.product.name.lowercase(Locale.US).contains(q) }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search saved quotes (Customer, Ref, Dealer, Product)...") },
            singleLine = true,
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    TextButton(onClick = { searchQuery = "" }) { Text("✕") }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("Saved Quotations (${filtered.size})", fontSize = 12.sp, color = sub)
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Text(
                    "No quotations saved yet. Generate or save a quotation from 'Make Quotation' and it will appear here for future viewing, sharing, or editing.",
                    modifier = Modifier.padding(16.dp),
                    color = sub,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { quote ->
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .animateItem(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        quote.quoteRef,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(quote.dateStr, fontSize = 12.sp, color = sub)
                            }
                            Text(
                                quote.customerCompany,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (quote.customerName.isNotBlank() || quote.dealerName.isNotBlank()) {
                                Text(
                                    buildString {
                                        if (quote.customerName.isNotBlank()) append("Attn: ${quote.customerName}")
                                        if (quote.dealerName.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append("Dealer: ${quote.dealerName}")
                                        }
                                    },
                                    fontSize = 12.sp,
                                    color = sub
                                )
                            }
                            Text(
                                "${quote.lines.size} item(s): " + quote.lines.joinToString(", ") { "${it.product.name} (×${it.qty})" },
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Net Total: ${formatInr(quote.totalNetBasic)}", fontSize = 12.sp, color = sub)
                                Text(
                                    "Final: ${formatInr(quote.grandTotal)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { onEditQuote(quote) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { generateAndShareQuotationPdf(context, quote, previewOnly = true) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text("Preview", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { generateAndShareQuotationPdf(context, quote, previewOnly = false) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text("Share", fontSize = 12.sp)
                                }
                                TextButton(
                                    onClick = { onDeleteQuote(quote.id) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text("Del", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun buildTextQuotation(q: SavedQuotation): String {
    val sb = StringBuilder()
    sb.append("*$COMPANY_NAME*\n")
    sb.append("_${COMPANY_ADDRESS}_\n\n")
    sb.append("*QUOTATION / COMMERCIAL OFFER*\n")
    sb.append("Ref: ${q.quoteRef} | Date: ${q.dateStr}\n")
    sb.append("*To:* ${q.customerCompany}")
    if (q.customerName.isNotBlank()) sb.append(" (Attn: ${q.customerName})")
    sb.append("\n\n")

    q.lines.forEachIndexed { idx, l ->
        sb.append("${idx + 1}. *${l.product.name}* (${l.product.code}) — Qty: ${l.qty}\n")
        sb.append("   Net Basic: ${formatInr(l.lineTaxableBasic)} + GST (${f2(l.product.gstPercent)}%): ${formatInr(l.lineGstAmount)} = *Final Amount: ${formatInr(l.lineTotalInclGst)}*\n\n")
    }

    sb.append("*Net Total (Excl. GST):* ${formatInr(q.totalNetBasic)}\n")
    sb.append("*Total GST:* ${formatInr(q.totalGst)}\n")
    sb.append("*Final Amount (Incl. GST): ${formatInr(q.grandTotal)}*\n\n")

    sb.append("*Terms & Conditions:*\n")
    val dealerText = if (q.dealerName.isNotBlank()) q.dealerName else "Authorized Channel Partner"
    sb.append("1. *Billing:* Billing will be done through our Authorized Channel Partner — *$dealerText*.\n")
    sb.append("2. *Delivery Charges:* Delivery is free for Ground Floor; any additional floor or mezzanine floor delivery charges will be extra.\n")
    sb.append("3. *Payment:* 100% Advance.\n")
    sb.append("4. *Delivery Schedule:* ${q.deliveryWeeks} Weeks from receipt of clear PO & advance.\n")
    sb.append("5. *Offer Validity:* ${q.validityDays} Days.\n")
    if (q.extraRemarks.isNotBlank()) {
        sb.append("6. *Note:* ${q.extraRemarks}\n")
    }
    sb.append("\nWarm Regards,\n*$SIGNATORY_NAME*\n$SIGNATORY_ROLE\nMob: $SIGNATORY_PHONE\nEmail: $SIGNATORY_EMAIL\n$COMPANY_NAME\n$COMPANY_ADDRESS")
    return sb.toString()
}

private fun twoDigitWords(n: Int): String {
    val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")
    return when {
        n == 0 -> ""
        n < 20 -> ones[n]
        n % 10 == 0 -> tens[n / 10]
        else -> "${tens[n / 10]} ${ones[n % 10]}"
    }
}

private fun numberToIndianWords(num: Long): String {
    if (num == 0L) return "Zero"
    var n = num
    val parts = mutableListOf<String>()
    val crore = n / 10_000_000L
    if (crore > 0) {
        parts.add("${numberToIndianWords(crore)} Crore")
        n %= 10_000_000L
    }
    val lakh = n / 100_000L
    if (lakh > 0) {
        parts.add("${twoDigitWords(lakh.toInt())} Lakh")
        n %= 100_000L
    }
    val thousand = n / 1_000L
    if (thousand > 0) {
        parts.add("${twoDigitWords(thousand.toInt())} Thousand")
        n %= 1_000L
    }
    val hundred = n / 100L
    if (hundred > 0) {
        parts.add("${twoDigitWords(hundred.toInt())} Hundred")
        n %= 100L
    }
    if (n > 0) {
        parts.add(twoDigitWords(n.toInt()))
    }
    return parts.joinToString(" ")
}

fun amountToIndianWords(amount: Double): String {
    val totalPaise = (kotlin.math.abs(amount) * 100.0).roundToLong()
    val rupees = totalPaise / 100L
    val paise = (totalPaise % 100L).toInt()
    val prefix = "Rupees ${numberToIndianWords(rupees)}"
    return if (paise > 0) "$prefix and ${twoDigitWords(paise)} Paise Only" else "$prefix Only"
}

private fun formatPdfAmount(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 2
    nf.minimumFractionDigits = 2
    return nf.format(amount)
}

private fun wrapPdfText(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return emptyList()
    val words = text.trim().split(Regex("\\s+"))
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    for (w in words) {
        val candidate = if (current.isEmpty()) w else "$current $w"
        if (paint.measureText(candidate) <= maxWidth) {
            current = StringBuilder(candidate)
        } else {
            if (current.isNotEmpty()) lines.add(current.toString())
            current = StringBuilder(w)
        }
    }
    if (current.isNotEmpty()) lines.add(current.toString())
    return lines
}

/**
 * Draws the crisp geometric Gunnebo "G" circular corporate emblem on PDF Canvas.
 */
private fun drawGunneboGLogo(
    canvas: android.graphics.Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    onDarkBg: Boolean = true,
    alpha: Int = 255
) {
    // Outer badge circle
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = if (onDarkBg) android.graphics.Color.argb(alpha, 0, 51, 87) else android.graphics.Color.argb(alpha, 0, 76, 124)
    }
    canvas.drawCircle(cx, cy, radius, badgePaint)

    // Subtle lower-right lighter blue sheen wedge
    val ringRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
    val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb((alpha * 0.45f).toInt().coerceIn(0, 255), 0, 144, 212)
    }
    canvas.drawArc(ringRect, -18f, 150f, true, sheenPaint)

    // Outer cyan security border ring
    val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = radius * 0.11f
        color = if (onDarkBg) android.graphics.Color.argb(alpha, 56, 189, 248) else android.graphics.Color.argb(alpha, 0, 144, 212)
    }
    canvas.drawCircle(cx, cy, radius * 0.88f, outerStroke)

    // Bold geometric "G" arc + crossbar
    val gRadius = radius * 0.48f
    val gRect = RectF(cx - gRadius, cy - gRadius, cx + gRadius, cy + gRadius)
    val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = radius * 0.24f
        strokeCap = Paint.Cap.ROUND
        color = android.graphics.Color.argb(alpha, 255, 255, 255)
    }
    // Sweep counter-clockwise around the circle from -45 deg (upper right) to +1 deg (right middle)
    canvas.drawArc(gRect, -45f, -313f, false, gPaint)
    // Crossbar of "G"
    canvas.drawLine(cx + gRadius * 0.04f, cy + gRadius * 0.02f, cx + gRadius * 0.98f, cy + gRadius * 0.02f, gPaint)

    // Iconic Gunnebo sky-blue accent dot at the upper-right opening
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(alpha, 56, 189, 248)
    }
    canvas.drawCircle(cx + gRadius * 0.92f, cy - gRadius * 0.78f, radius * 0.12f, dotPaint)
}

/**
 * Draws the crisp Steelage security shield emblem with stylized "S" mark on PDF Canvas.
 */
private fun drawSteelageShieldLogo(
    canvas: android.graphics.Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    alpha: Int = 255
) {
    val w = size
    val h = size * 1.1f
    val left = cx - w / 2f
    val right = cx + w / 2f
    val top = cy - h / 2f
    val bottom = cy + h / 2f

    fun makeShield(inset: Float): Path {
        val l = left + inset
        val r = right - inset
        val t = top + inset
        val b = bottom - inset
        val midY = t + (b - t) * 0.48f
        return Path().apply {
            moveTo(cx, t)
            lineTo(r, t + (b - t) * 0.16f)
            lineTo(r, midY)
            cubicTo(r, t + (b - t) * 0.76f, cx + (r - cx) * 0.52f, t + (b - t) * 0.91f, cx, b)
            cubicTo(cx - (cx - l) * 0.52f, t + (b - t) * 0.91f, l, t + (b - t) * 0.76f, l, midY)
            lineTo(l, t + (b - t) * 0.16f)
            close()
        }
    }

    val outerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(alpha, 0, 76, 124)
    }
    canvas.drawPath(makeShield(0f), outerFill)

    // Right-half bright Gunnebo blue facet
    val rightHalf = Path().apply {
        val inset = size * 0.08f
        val r = right - inset
        val t = top + inset
        val b = bottom - inset
        val midY = t + (b - t) * 0.48f
        moveTo(cx, t)
        lineTo(r, t + (b - t) * 0.16f)
        lineTo(r, midY)
        cubicTo(r, t + (b - t) * 0.76f, cx + (r - cx) * 0.52f, t + (b - t) * 0.91f, cx, b)
        close()
    }
    val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(alpha, 0, 144, 212)
    }
    canvas.drawPath(rightHalf, facetPaint)

    val rimStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = size * 0.055f
        color = android.graphics.Color.argb(alpha, 255, 255, 255)
    }
    canvas.drawPath(makeShield(size * 0.085f), rimStroke)

    // Stylized bold "S"
    val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = size * 0.115f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.argb(alpha, 255, 255, 255)
    }
    val sPath = Path().apply {
        moveTo(cx + size * 0.17f, cy - size * 0.18f)
        cubicTo(cx + size * 0.12f, cy - size * 0.27f, cx - size * 0.18f, cy - size * 0.26f, cx - size * 0.17f, cy - size * 0.10f)
        cubicTo(cx - size * 0.16f, cy + size * 0.02f, cx + size * 0.18f, cy + size * 0.00f, cx + size * 0.18f, cy + size * 0.15f)
        cubicTo(cx + size * 0.18f, cy + size * 0.28f, cx - size * 0.13f, cy + size * 0.28f, cx - size * 0.19f, cy + size * 0.18f)
    }
    canvas.drawPath(sPath, sPaint)
}

fun generateAndShareQuotationPdf(
    context: Context,
    q: SavedQuotation,
    previewOnly: Boolean = false
) {
    try {
        val pdf = PdfDocument()
        // A4 size at 72 DPI: 595 x 842 pts
        val pageWidth = 595
        val pageHeight = 842
        val pageWf = pageWidth.toFloat()
        val pageHf = pageHeight.toFloat()
        val margin = 28f
        val contentRight = pageWf - margin
        val contentWidth = contentRight - margin

        // Corporate Gunnebo Blue & White Palette
        val cDeepBlue = android.graphics.Color.rgb(0, 51, 87)      // #003357
        val cBlue = android.graphics.Color.rgb(0, 76, 124)         // #004C7C
        val cMidBlue = android.graphics.Color.rgb(0, 114, 181)     // #0072B5
        val cSky = android.graphics.Color.rgb(0, 144, 212)         // #0090D4
        val cIce = android.graphics.Color.rgb(230, 242, 250)       // #E6F2FA
        val cIceSoft = android.graphics.Color.rgb(242, 248, 253)   // #F2F8FD
        val cWash = android.graphics.Color.rgb(248, 251, 255)      // #F8FBFF
        val cBorder = android.graphics.Color.rgb(184, 211, 232)    // #B8D3E8
        val cBorderStrong = android.graphics.Color.rgb(0, 76, 124)
        val cTextDark = android.graphics.Color.rgb(10, 34, 57)
        val cTextMuted = android.graphics.Color.rgb(69, 98, 125)

        val pWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.FILL }
        val pBlue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cBlue; style = Paint.Style.FILL }
        val pSky = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cSky; style = Paint.Style.FILL }
        val pIce = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cIce; style = Paint.Style.FILL }
        val pIceSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cIceSoft; style = Paint.Style.FILL }
        val pWash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cWash; style = Paint.Style.FILL }
        val pBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cBorder; strokeWidth = 0.9f; style = Paint.Style.STROKE }
        val pBorderGuide = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(218, 233, 246); strokeWidth = 0.6f; style = Paint.Style.STROKE }
        val pFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cBorderStrong; strokeWidth = 1.2f; style = Paint.Style.STROKE }
        val pFrameInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cSky; strokeWidth = 0.5f; style = Paint.Style.STROKE }

        val pCompanyWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pTaglineWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(187, 227, 250)
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pAddrWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(225, 240, 252)
            textSize = 7.4f
        }
        val pSectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cBlue
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pTitleBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cDeepBlue
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cTextDark
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pBoldRight = Paint(pBold).apply { textAlign = Paint.Align.RIGHT }
        val pBoldBlue = Paint(pBold).apply { color = cBlue }
        val pRegular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cTextDark
            textSize = 8.3f
        }
        val pRegularRight = Paint(pRegular).apply { textAlign = Paint.Align.RIGHT }
        val pRegularCenter = Paint(pRegular).apply { textAlign = Paint.Align.CENTER }
        val pSmallMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cTextMuted
            textSize = 7.4f
        }
        val pSmallMutedRight = Paint(pSmallMuted).apply { textAlign = Paint.Align.RIGHT }
        val pTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pTableHeaderRight = Paint(pTableHeader).apply { textAlign = Paint.Align.RIGHT }
        val pTableHeaderCenter = Paint(pTableHeader).apply { textAlign = Paint.Align.CENTER }
        val pGrandWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pGrandWhiteRight = Paint(pGrandWhite).apply { textAlign = Paint.Align.RIGHT }

        // Precompute table columns (Clean: NO Unit Basic & NO Discount %)
        val colSrCenter = margin + 14f
        val colDescX = margin + 32f
        val colDescMaxW = 240f
        val colQtyCenter = 316f
        val colNetRight = 406f
        val colGstRight = 472f
        val colFinalRight = contentRight - 8f

        // Measure every row height up front so pagination & Page X of Y are 100% exact
        val rowLayouts = q.lines.map { line ->
            val nameLines = wrapPdfText(line.product.name, pBold, colDescMaxW).take(3)
            val rowH = kotlin.math.max(30f, 16f + nameLines.size * 10.5f)
            Triple(line, nameLines, rowH)
        }

        val firstPageTableStart = 242f
        val contPageTableStart = 96f
        val footerTopY = 794f
        // Reserve full lower section (Summary + Trust bar + Terms + Signatures) on final page
        val finalPageBottomReserve = 312f
        val finalPageTableLimit = footerTopY - finalPageBottomReserve // ~482f
        val contPageTableLimit = footerTopY - 26f // ~768f

        // Paginate rows cleanly
        val pages = mutableListOf<List<Triple<QuoteLine, List<String>, Float>>>()
        var cursor = 0
        var isFirst = true
        while (cursor < rowLayouts.size || pages.isEmpty()) {
            val startY = if (isFirst) firstPageTableStart else contPageTableStart
            var yAcc = startY
            val currentPageRows = mutableListOf<Triple<QuoteLine, List<String>, Float>>()
            while (cursor < rowLayouts.size) {
                val rH = rowLayouts[cursor].third
                val isPotentiallyLast = (cursor == rowLayouts.lastIndex)
                val limit = if (isPotentiallyLast) finalPageTableLimit else contPageTableLimit
                if (currentPageRows.isNotEmpty() && yAcc + rH > limit) break
                currentPageRows.add(rowLayouts[cursor])
                yAcc += rH
                cursor++
            }
            pages.add(currentPageRows)
            isFirst = false
            if (cursor >= rowLayouts.size) break
        }
        // If last page's rows overflow into the bottom reserve block, push an empty summary page
        val lastPageStart = if (pages.size == 1) firstPageTableStart else contPageTableStart
        val lastPageRowsH = pages.last().sumOf { it.third.toDouble() }.toFloat()
        if (lastPageStart + lastPageRowsH > finalPageTableLimit) {
            pages.add(emptyList())
        }
        val totalPages = pages.size

        fun drawFullPageDecor(canvas: android.graphics.Canvas, pageNum: Int, isFirstPage: Boolean) {
            // 1. Crisp pure white full-page base with soft blue-tinted wash
            canvas.drawRect(0f, 0f, pageWf, pageHf, pWhite)
            val bgGrad = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, pageHf,
                    intArrayOf(
                        android.graphics.Color.rgb(235, 245, 253),
                        android.graphics.Color.rgb(255, 255, 255),
                        android.graphics.Color.rgb(245, 250, 255),
                        android.graphics.Color.rgb(228, 241, 252)
                    ),
                    floatArrayOf(0f, 0.25f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, pageWf, pageHf, bgGrad)

            // 2. Decorative diagonal corporate blue geometric accents (subtle, authoritative)
            val diagTop = Path().apply {
                moveTo(pageWf - 220f, 0f)
                lineTo(pageWf, 0f)
                lineTo(pageWf, 210f)
                close()
            }
            canvas.drawPath(diagTop, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(18, 0, 144, 212)
                style = Paint.Style.FILL
            })
            val diagBot = Path().apply {
                moveTo(0f, footerTopY)
                lineTo(0f, footerTopY - 190f)
                lineTo(240f, footerTopY)
                close()
            }
            canvas.drawPath(diagBot, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(16, 0, 76, 124)
                style = Paint.Style.FILL
            })

            // 3. Subtle Centered Watermark: Gunnebo "G" + "GUNNEBO • STEELAGE"
            drawGunneboGLogo(canvas, pageWf / 2f, pageHf * 0.44f, 88f, onDarkBg = false, alpha = 22)
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(24, 0, 76, 124)
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.16f
            }
            canvas.drawText("GUNNEBO  •  STEELAGE", pageWf / 2f, pageHf * 0.44f + 110f, wmPaint)

            // 4. Corporate Full-Page Outer Blue Border Frame
            canvas.drawRect(14f, 14f, pageWf - 14f, pageHf - 14f, pFrame)
            canvas.drawRect(18f, 18f, pageWf - 18f, footerTopY - 4f, pFrameInner)

            // 5. Header Band
            if (isFirstPage) {
                val hdrBottom = 108f
                val hdrGrad = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, pageWf, hdrBottom,
                        intArrayOf(cDeepBlue, cBlue, cMidBlue),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, pageWf, hdrBottom, hdrGrad)
                // Geometric accent triangle inside header
                val hdrAccent = Path().apply {
                    moveTo(pageWf - 185f, 0f)
                    lineTo(pageWf, 0f)
                    lineTo(pageWf, hdrBottom)
                    lineTo(pageWf - 135f, hdrBottom)
                    close()
                }
                canvas.drawPath(hdrAccent, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(40, 255, 255, 255)
                })
                // Bright cyan accent bar below header
                canvas.drawRect(0f, hdrBottom, pageWf, hdrBottom + 4f, pSky)

                // Left: Crisp Gunnebo "G" Logo
                drawGunneboGLogo(canvas, 58f, 54f, 29f, onDarkBg = true)

                // Center-left: Company Name, Tagline, Address
                canvas.drawText(COMPANY_NAME.uppercase(Locale.US), 98f, 38f, pCompanyWhite)
                canvas.drawText(COMPANY_TAGLINE, 98f, 52f, pTaglineWhite)
                val addrLines = wrapPdfText(COMPANY_ADDRESS, pAddrWhite, 285f)
                var ay = 68f
                addrLines.take(2).forEach {
                    canvas.drawText(it, 98f, ay, pAddrWhite)
                    ay += 10.5f
                }
                canvas.drawText("Mob: $SIGNATORY_PHONE   |   Email: $SIGNATORY_EMAIL", 98f, 92f, pAddrWhite)

                // Right: Steelage Heritage Badge + "GENUINE QUOTE" pill
                val pillLeft = 442f
                val pillRect = RectF(pillLeft, 16f, contentRight, 92f)
                canvas.drawRoundRect(pillRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(42, 255, 255, 255)
                })
                canvas.drawRoundRect(pillRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(130, 125, 211, 252)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                })
                drawSteelageShieldLogo(canvas, (pillLeft + contentRight) / 2f, 36f, 23f)
                val steelTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.14f
                }
                canvas.drawText("STEELAGE", (pillLeft + contentRight) / 2f, 64f, steelTitle)
                val steelSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(187, 227, 250)
                    textSize = 6.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("TRUSTED SINCE 1932", (pillLeft + contentRight) / 2f, 74.5f, steelSub)
                canvas.drawText("✓ GENUINE QUOTE", (pillLeft + contentRight) / 2f, 85f, steelSub)

                // Title Strip below Header
                val titleRect = RectF(margin, 120f, contentRight, 146f)
                canvas.drawRoundRect(titleRect, 5f, 5f, pIce)
                canvas.drawRoundRect(titleRect, 5f, 5f, pBorder)
                canvas.drawRect(margin, 120f, margin + 5f, 146f, pBlue)
                canvas.drawText("COMMERCIAL QUOTATION / PROPOSAL", margin + 14f, 137f, pTitleBar)
                val refRight = Paint(pBoldBlue).apply { textAlign = Paint.Align.RIGHT; textSize = 8.4f }
                canvas.drawText("Ref: ${q.quoteRef}   |   Date: ${q.dateStr}", contentRight - 10f, 136.5f, refRight)

                // Two-Column Customer & Partner Details Cards
                val cardTop = 154f
                val cardBottom = 228f
                val leftCardRight = 328f
                val rightCardLeft = 338f

                // Left Card: Customer
                val custRect = RectF(margin, cardTop, leftCardRight, cardBottom)
                canvas.drawRoundRect(custRect, 5f, 5f, pWhite)
                canvas.drawRoundRect(custRect, 5f, 5f, pBorder)
                canvas.drawRect(margin, cardTop, leftCardRight, cardTop + 17f, pBlue)
                val hdrSmallWhite = Paint(pTableHeader).apply { textSize = 7.6f }
                canvas.drawText("QUOTATION PREPARED FOR", margin + 8f, cardTop + 11.5f, hdrSmallWhite)
                canvas.drawText(q.customerCompany, margin + 8f, cardTop + 31f, Paint(pBold).apply { textSize = 10f })
                var cyInfo = cardTop + 44f
                if (q.customerName.isNotBlank()) {
                    canvas.drawText("Kind Attn: ${q.customerName}", margin + 8f, cyInfo, pRegular)
                    cyInfo += 11.5f
                }
                if (q.customerPhone.isNotBlank()) {
                    canvas.drawText("Contact / Location: ${q.customerPhone}", margin + 8f, cyInfo, pRegular)
                    cyInfo += 11.5f
                }
                canvas.drawText(
                    "Subject: Commercial Offer — Physical Security Solutions",
                    margin + 8f,
                    kotlin.math.min(cardBottom - 7f, cyInfo + 1f),
                    pSmallMuted
                )

                // Right Card: Authorized Channel Partner & Quote Metadata
                val partnerRect = RectF(rightCardLeft, cardTop, contentRight, cardBottom)
                canvas.drawRoundRect(partnerRect, 5f, 5f, pIceSoft)
                canvas.drawRoundRect(partnerRect, 5f, 5f, pBorder)
                canvas.drawRect(rightCardLeft, cardTop, contentRight, cardTop + 17f, pBlue)
                canvas.drawText("CHANNEL PARTNER & OFFER INFO", rightCardLeft + 8f, cardTop + 11.5f, hdrSmallWhite)
                val dealerVal = q.dealerName.ifBlank { "Authorized Channel Partner" }
                val metaPairs = listOf(
                    "Channel Partner:" to dealerVal.take(28),
                    "Delivery Schedule:" to "${q.deliveryWeeks} Weeks (ex clear PO)",
                    "Offer Validity:" to "${q.validityDays} Days from Quote Date",
                    "Currency / Tax:" to "INR (Rs.)  •  GST Applicable"
                )
                var my = cardTop + 30f
                metaPairs.forEach { (k, v) ->
                    canvas.drawText(k, rightCardLeft + 8f, my, pSmallMuted)
                    canvas.drawText(v, rightCardLeft + 82f, my, Paint(pBold).apply { textSize = 7.7f })
                    my += 12f
                }
            } else {
                // Compact branded header for continuation pages
                val cHdrBottom = 64f
                val hdrGrad = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, pageWf, cHdrBottom,
                        intArrayOf(cDeepBlue, cBlue, cMidBlue),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, pageWf, cHdrBottom, hdrGrad)
                canvas.drawRect(0f, cHdrBottom, pageWf, cHdrBottom + 3f, pSky)
                drawGunneboGLogo(canvas, 48f, 32f, 18f, onDarkBg = true)
                canvas.drawText(COMPANY_NAME.uppercase(Locale.US), 76f, 29f, Paint(pCompanyWhite).apply { textSize = 11.5f })
                canvas.drawText("Ref: ${q.quoteRef}   |   Customer: ${q.customerCompany}   |   Date: ${q.dateStr}", 76f, 44f, pAddrWhite)
                drawSteelageShieldLogo(canvas, contentRight - 22f, 32f, 20f)
                canvas.drawText("QUOTATION (CONTD.) — PAGE $pageNum OF $totalPages", margin, 84f, pSectionTitle)
            }

            // 6. Full-Width Corporate Blue Footer Band at bottom of every page
            canvas.drawRect(0f, footerTopY - 3f, pageWf, footerTopY, pSky)
            val ftrGrad = Paint().apply {
                shader = LinearGradient(
                    0f, footerTopY, pageWf, pageHf,
                    intArrayOf(cDeepBlue, cBlue),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, footerTopY, pageWf, pageHf, ftrGrad)
            drawGunneboGLogo(canvas, 42f, footerTopY + 24f, 12f, onDarkBg = true)
            canvas.drawText(
                COMPANY_BRANDS,
                62f,
                footerTopY + 20f,
                Paint(pTaglineWhite).apply { color = android.graphics.Color.WHITE; textSize = 8f }
            )
            canvas.drawText(
                "Thane Office: $COMPANY_ADDRESS   •   $COMPANY_WEBSITE",
                62f,
                footerTopY + 32f,
                Paint(pAddrWhite).apply { textSize = 6.8f }
            )
            val pgPaint = Paint(pTaglineWhite).apply {
                color = android.graphics.Color.WHITE
                textSize = 8f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Page $pageNum of $totalPages", contentRight, footerTopY + 20f, pgPaint)
            canvas.drawText(
                "Computer Generated Genuine Offer",
                contentRight,
                footerTopY + 32f,
                Paint(pAddrWhite).apply { textSize = 6.6f; textAlign = Paint.Align.RIGHT }
            )
        }

        fun drawTableHeader(canvas: android.graphics.Canvas, yPos: Float) {
            val h = 23f
            val hGrad = Paint().apply {
                shader = LinearGradient(margin, yPos, contentRight, yPos, cDeepBlue, cMidBlue, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(margin, yPos, contentRight, yPos + h, hGrad)
            val thL = Paint(pTableHeader).apply { textSize = 7.7f }
            val thC = Paint(pTableHeaderCenter).apply { textSize = 7.7f }
            val thR = Paint(pTableHeaderRight).apply { textSize = 7.7f }
            canvas.drawText("#", colSrCenter, yPos + 14.5f, thC)
            canvas.drawText("Item Code & Description", colDescX, yPos + 14.5f, thL)
            canvas.drawText("Qty", colQtyCenter, yPos + 14.5f, thC)
            canvas.drawText("Net Basic (Rs.)", colNetRight, yPos + 14.5f, thR)
            canvas.drawText("GST (Rs.)", colGstRight, yPos + 14.5f, thR)
            canvas.drawText("Final Amt (Rs.)", colFinalRight, yPos + 14.5f, thR)
        }

        var globalIdx = 0
        pages.forEachIndexed { pageIdx, pageRows ->
            val pageNum = pageIdx + 1
            val isFirstPage = pageIdx == 0
            val isLastPage = pageIdx == pages.lastIndex
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas

            drawFullPageDecor(canvas, pageNum, isFirstPage)

            val tableStartY = if (isFirstPage) firstPageTableStart else contPageTableStart
            var y = tableStartY

            if (pageRows.isNotEmpty()) {
                drawTableHeader(canvas, y)
                y += 23f

                pageRows.forEach { (line, nameLines, rowH) ->
                    if (globalIdx % 2 == 1) {
                        canvas.drawRect(margin, y, contentRight, y + rowH, pIceSoft)
                    } else {
                        canvas.drawRect(margin, y, contentRight, y + rowH, Paint(pWhite).apply { alpha = 215 })
                    }
                    canvas.drawRect(margin, y, contentRight, y + rowH, pBorder)

                    // Light vertical column dividers for crisp corporate look
                    listOf(margin + 28f, 298f, 334f, 414f, 480f).forEach { vx ->
                        canvas.drawLine(vx, y, vx, y + rowH, pBorderGuide)
                    }

                    canvas.drawText("${globalIdx + 1}", colSrCenter, y + 14f, pRegularCenter)
                    var ty = y + 12f
                    nameLines.forEach { nl ->
                        canvas.drawText(nl, colDescX, ty, pBold)
                        ty += 10.2f
                    }
                    canvas.drawText("Code: ${line.product.code}", colDescX, ty + 1f, pSmallMuted)

                    canvas.drawText("${line.qty}", colQtyCenter, y + 15f, pRegularCenter)
                    canvas.drawText(formatPdfAmount(line.lineTaxableBasic), colNetRight, y + 15f, pRegularRight)
                    canvas.drawText("${f2(line.product.gstPercent)}%", colGstRight, y + 12f, pSmallMutedRight)
                    canvas.drawText(formatPdfAmount(line.lineGstAmount), colGstRight, y + 23f, pRegularRight)
                    canvas.drawText(formatPdfAmount(line.lineTotalInclGst), colFinalRight, y + 15f, pBoldRight)

                    y += rowH
                    globalIdx++
                }
            }

            // Full-page visual fill: gracefully extend the crisp blue table grid on the last page
            // so even a 1-item quote covers the entire A4 page cleanly and professionally.
            if (isLastPage) {
                val targetTableBottom = 472f
                if (y < targetTableBottom && pageRows.isNotEmpty()) {
                    // Fill remaining space with subtle ruled blue-white guide rows
                    val emptyH = 26f
                    var gy = y
                    while (gy + emptyH <= targetTableBottom) {
                        val bandPaint = if (((gy - y) / emptyH).toInt() % 2 == 0) pWhite else pWash
                        canvas.drawRect(margin, gy, contentRight, gy + emptyH, Paint(bandPaint).apply { alpha = 155 })
                        canvas.drawRect(margin, gy, contentRight, gy + emptyH, pBorderGuide)
                        listOf(margin + 28f, 298f, 334f, 414f, 480f).forEach { vx ->
                            canvas.drawLine(vx, gy, vx, gy + emptyH, pBorderGuide)
                        }
                        gy += emptyH
                    }
                    // End-of-items subtle marker in the middle of the filler area if lots of room
                    if (targetTableBottom - y >= 50f) {
                        val notePaint = Paint(pSmallMuted).apply {
                            textAlign = Paint.Align.CENTER
                            color = android.graphics.Color.argb(150, 69, 98, 125)
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                        }
                        canvas.drawText("— End of Quotation Items (${q.lines.size} item${if (q.lines.size == 1) "" else "s"}) —", (margin + contentRight) / 2f, y + 16f, notePaint)
                    }
                    y = gy
                }
                // Crisp bottom rule of table
                if (pageRows.isNotEmpty()) {
                    canvas.drawLine(margin, y, contentRight, y, pFrame)
                }

                // Anchor lower executive sections right down to the footer band
                val sumTop = kotlin.math.max(y + 12f, 486f)
                val sumH = 74f

                // Left Box: Amount in Words + Confidentiality Note
                val wordsRect = RectF(margin, sumTop, 326f, sumTop + sumH)
                canvas.drawRoundRect(wordsRect, 5f, 5f, pIceSoft)
                canvas.drawRoundRect(wordsRect, 5f, 5f, pBorder)
                canvas.drawRect(margin, sumTop, 326f, sumTop + 16f, pBlue)
                canvas.drawText("FINAL AMOUNT IN WORDS (INR)", margin + 8f, sumTop + 11f, Paint(pTableHeader).apply { textSize = 7.4f })
                val wordLines = wrapPdfText(amountToIndianWords(q.grandTotal), pBoldBlue, 282f)
                var wy = sumTop + 31f
                wordLines.take(3).forEach { wl ->
                    canvas.drawText(wl, margin + 8f, wy, Paint(pBoldBlue).apply { textSize = 8.4f })
                    wy += 11f
                }
                canvas.drawText(
                    "Note: Pricing is valid for this offer only. E. & O.E.",
                    margin + 8f,
                    sumTop + sumH - 8f,
                    pSmallMuted
                )

                // Right Box: Quotation Totals Summary Card
                val sumLeft = 336f
                val sumRect = RectF(sumLeft, sumTop, contentRight, sumTop + sumH)
                canvas.drawRoundRect(sumRect, 5f, 5f, pWhite)
                canvas.drawRoundRect(sumRect, 5f, 5f, pFrame)

                canvas.drawText("Net Total (Excl. GST):", sumLeft + 10f, sumTop + 17f, pRegular)
                canvas.drawText(formatPlainInr(q.totalNetBasic), contentRight - 10f, sumTop + 17f, pRegularRight)
                canvas.drawLine(sumLeft + 8f, sumTop + 24f, contentRight - 8f, sumTop + 24f, pBorderGuide)

                canvas.drawText("Total GST:", sumLeft + 10f, sumTop + 38f, pRegular)
                canvas.drawText("+ ${formatPlainInr(q.totalGst)}", contentRight - 10f, sumTop + 38f, pRegularRight)

                val totalBarRect = RectF(sumLeft, sumTop + 47f, contentRight, sumTop + sumH)
                canvas.drawRect(totalBarRect, Paint().apply {
                    shader = LinearGradient(sumLeft, sumTop + 47f, contentRight, sumTop + sumH, cDeepBlue, cMidBlue, Shader.TileMode.CLAMP)
                })
                canvas.drawText("FINAL AMOUNT:", sumLeft + 10f, sumTop + 64f, pGrandWhite)
                canvas.drawText(formatPlainInr(q.grandTotal), contentRight - 10f, sumTop + 64f, pGrandWhiteRight)

                // Brand Trust Strip (Gunnebo & Steelage Assurance)
                val trustTop = sumTop + sumH + 9f
                val trustH = 22f
                val trustRect = RectF(margin, trustTop, contentRight, trustTop + trustH)
                canvas.drawRoundRect(trustRect, 4f, 4f, pIce)
                canvas.drawRoundRect(trustRect, 4f, 4f, pBorder)
                val trustText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cDeepBlue
                    textSize = 6.8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(
                    "● BIS Certified Security Solutions   ● 250+ Yrs Global Gunnebo Heritage   ● Steelage — Since 1932   ● Pan-India Service",
                    (margin + contentRight) / 2f,
                    trustTop + 13.5f,
                    trustText
                )

                // Commercial Terms & Conditions Box
                val termsTop = trustTop + trustH + 9f
                val termsH = 92f
                val termsRect = RectF(margin, termsTop, contentRight, termsTop + termsH)
                canvas.drawRoundRect(termsRect, 5f, 5f, pWash)
                canvas.drawRoundRect(termsRect, 5f, 5f, pBorder)
                canvas.drawRect(margin, termsTop, contentRight, termsTop + 16f, pBlue)
                canvas.drawText("COMMERCIAL TERMS & CONDITIONS", margin + 8f, termsTop + 11f, Paint(pTableHeader).apply { textSize = 7.6f })

                val dealerDisplay = if (q.dealerName.isNotBlank()) q.dealerName else "our Authorized Channel Partner"
                val termsLines = mutableListOf(
                    "1. Billing: Billing will be executed through our Authorized Channel Partner — $dealerDisplay.",
                    "2. Delivery Charges: Free for Ground Floor delivery; any additional floor or mezzanine floor delivery charges will be extra.",
                    "3. Payment Terms: 100% Advance along with Purchase Order.",
                    "4. Delivery Schedule: ${q.deliveryWeeks} Weeks from receipt of technically & commercially clear PO and advance.",
                    "5. Offer Validity: ${q.validityDays} Days from the date of quotation."
                )
                if (q.extraRemarks.isNotBlank()) {
                    termsLines.add("6. Remarks: ${q.extraRemarks}")
                }
                var ty = termsTop + 28f
                termsLines.forEachIndexed { i, clause ->
                    val cPaint = if (i == 0) Paint(pBold).apply { textSize = 7.6f } else Paint(pRegular).apply { textSize = 7.5f }
                    val wrapped = wrapPdfText(clause, cPaint, contentWidth - 18f)
                    wrapped.forEach { wLine ->
                        if (ty < termsTop + termsH - 5f) {
                            canvas.drawText(wLine, margin + 8f, ty, cPaint)
                            ty += 10.2f
                        }
                    }
                    ty += 1.2f
                }

                // Dual Signature & Customer Acceptance Row
                val sigTop = termsTop + termsH + 10f
                val sigBottom = footerTopY - 11f
                val sigLeftRight = 352f
                val sigRightLeft = 362f

                // Left: Authorized Signatory Card with Gunnebo "G" verification seal
                val sigRect = RectF(margin, sigTop, sigLeftRight, sigBottom)
                canvas.drawRoundRect(sigRect, 5f, 5f, pWhite)
                canvas.drawRoundRect(sigRect, 5f, 5f, pBorder)
                canvas.drawRect(margin, sigTop, sigLeftRight, sigTop + 15f, pIce)
                canvas.drawText("FOR ${COMPANY_NAME.uppercase(Locale.US)}", margin + 8f, sigTop + 10.5f, Paint(pSectionTitle).apply { textSize = 7.2f })
                drawGunneboGLogo(canvas, sigLeftRight - 32f, sigTop + 42f, 18f, onDarkBg = false, alpha = 225)
                canvas.drawText(SIGNATORY_NAME, margin + 8f, sigTop + 31f, Paint(pBold).apply { textSize = 9.5f })
                canvas.drawText(SIGNATORY_ROLE, margin + 8f, sigTop + 42f, Paint(pRegular).apply { textSize = 7.8f })
                canvas.drawText("Mob: $SIGNATORY_PHONE  |  $SIGNATORY_EMAIL", margin + 8f, sigTop + 53f, Paint(pSmallMuted).apply { textSize = 7.2f })
                canvas.drawText("Authorized Signatory", margin + 8f, sigBottom - 7f, Paint(pBoldBlue).apply { textSize = 7.3f })

                // Right: Customer Acceptance Card
                val accRect = RectF(sigRightLeft, sigTop, contentRight, sigBottom)
                canvas.drawRoundRect(accRect, 5f, 5f, pIceSoft)
                canvas.drawRoundRect(accRect, 5f, 5f, pBorder)
                canvas.drawRect(sigRightLeft, sigTop, contentRight, sigTop + 15f, pIce)
                canvas.drawText("CUSTOMER ACCEPTANCE", sigRightLeft + 8f, sigTop + 10.5f, Paint(pSectionTitle).apply { textSize = 7.2f })
                canvas.drawLine(sigRightLeft + 10f, sigBottom - 20f, contentRight - 10f, sigBottom - 20f, pBorder)
                canvas.drawText("Authorized Sign, Stamp & Date", sigRightLeft + 10f, sigBottom - 9f, Paint(pSmallMuted).apply { textSize = 7.0f })
            }

            pdf.finishPage(page)
        }

        val safeRef = q.quoteRef.replace("/", "_")
        val outFile = File(context.cacheDir, "${safeRef}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        if (previewOnly) {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(Intent.createChooser(viewIntent, "Preview Quotation PDF"))
            } catch (_: Exception) {
                Toast.makeText(context, "No PDF viewer app found — opening share menu", Toast.LENGTH_SHORT).show()
                val shareFallback = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Quotation ${q.quoteRef} - ${q.customerCompany} ($COMPANY_NAME)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareFallback, "Share Quotation PDF"))
            }
        } else {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Quotation ${q.quoteRef} - ${q.customerCompany} ($COMPANY_NAME)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Quotation PDF"))
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Error creating PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

// ==========================================
// 4. PRICE LIST + MANUAL ADD PRODUCT SCREEN
// ==========================================
@Composable
fun PriceListAndAddScreen(
    priceList: List<PriceItem>,
    onProductAdded: (PriceItem) -> Unit,
    onProductDeleted: (PriceItem) -> Unit,
    onSelectForCalc: (PriceItem, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    var showAddForm by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("Custom Item") }
    var basicInput by remember { mutableStateOf("") }
    var gstInput by remember { mutableStateOf("18") }
    var mrpInput by remember { mutableStateOf("") }
    var lastEditedPriceField by remember { mutableStateOf("BASIC") }

    fun recalcPrices(newBasic: String, newMrp: String, newGst: String, edited: String) {
        basicInput = newBasic
        mrpInput = newMrp
        gstInput = newGst
        lastEditedPriceField = edited

        val g = newGst.toDoubleOrNull() ?: 18.0
        val factor = 1.0 + (g / 100.0)
        if (edited == "BASIC") {
            val b = newBasic.toDoubleOrNull()
            mrpInput = if (b != null && factor > 0) f2(b * factor) else ""
        } else if (edited == "MRP") {
            val m = newMrp.toDoubleOrNull()
            basicInput = if (m != null && factor > 0) f2(m / factor) else ""
        } else if (edited == "GST") {
            if (lastEditedPriceField == "MRP") {
                val m = newMrp.toDoubleOrNull()
                basicInput = if (m != null && factor > 0) f2(m / factor) else ""
            } else {
                val b = newBasic.toDoubleOrNull()
                mrpInput = if (b != null && factor > 0) f2(b * factor) else ""
            }
        }
    }

    var query by remember { mutableStateOf("") }
    val filtered = remember(query, priceList) {
        if (query.trim().isEmpty()) priceList else searchProducts(priceList, query)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Button(
            onClick = { showAddForm = !showAddForm },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (showAddForm) "▲ Hide Add Product Form" else "+ Add New Product Manually",
                fontWeight = FontWeight.Bold
            )
        }

        AnimatedVisibility(
            visible = showAddForm,
            enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                Column(
                    Modifier
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Add Product to Master Price List", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("Product Code *") },
                            placeholder = { Text("e.g. P0000999") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = categoryInput,
                            onValueChange = { categoryInput = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Item Name / Description *") },
                        placeholder = { Text("e.g. Defender Plus 61 KL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = basicInput,
                            onValueChange = {
                                val clean = it.filter { c -> c.isDigit() || c == '.' }
                                recalcPrices(clean, mrpInput, gstInput, "BASIC")
                            },
                            label = { Text("Basic Price *") },
                            singleLine = true,
                            modifier = Modifier.weight(1.1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = gstInput,
                            onValueChange = {
                                val clean = it.filter { c -> c.isDigit() || c == '.' }
                                recalcPrices(basicInput, mrpInput, clean, "GST")
                            },
                            label = { Text("GST %") },
                            suffix = { Text("%") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = mrpInput,
                            onValueChange = {
                                val clean = it.filter { c -> c.isDigit() || c == '.' }
                                recalcPrices(basicInput, clean, gstInput, "MRP")
                            },
                            label = { Text("With GST *") },
                            singleLine = true,
                            modifier = Modifier.weight(1.15f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Button(
                        onClick = {
                            val b = basicInput.toDoubleOrNull()
                            val m = mrpInput.toDoubleOrNull()
                            val g = gstInput.toDoubleOrNull() ?: 18.0
                            if (nameInput.isBlank() || b == null || m == null) {
                                Toast.makeText(context, "Please enter Item Name and Basic / With-GST Amount", Toast.LENGTH_SHORT).show()
                            } else {
                                val finalCode = codeInput.trim().ifEmpty { "CUST-${System.currentTimeMillis() % 100000}" }
                                onProductAdded(
                                    PriceItem(
                                        code = finalCode,
                                        name = nameInput.trim(),
                                        category = categoryInput.trim().ifEmpty { "Custom Item" },
                                        basic = b,
                                        mrp = m,
                                        gstPercent = g,
                                        isCustom = true
                                    )
                                )
                                codeInput = ""
                                nameInput = ""
                                basicInput = ""
                                mrpInput = ""
                                gstInput = "18"
                                showAddForm = false
                                Toast.makeText(context, "Product saved! Now available in Discount & Quotation.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Product", fontWeight = FontWeight.Bold)
                    }
                }
            }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search product in any format...") },
            placeholder = { Text("e.g. Cobra 94, Hallmark 276, AVA, 27012") },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { query = "" }) { Text("✕") }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Showing ${filtered.size} of ${priceList.size} items • Tap Basic or Incl. to load in calculator",
            fontSize = 12.sp,
            color = sub
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { "${it.isCustom}_${it.code}_${it.name}" }) { item ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.isCustom) {
                                TextButton(
                                    onClick = { onProductDeleted(item) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                }
                            }
                        }
                        Text(
                            "${item.code} • ${item.category} • GST ${f2(item.gstPercent)}%",
                            fontSize = 12.sp,
                            color = sub
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectForCalc(item, false) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Basic: ${formatInr(item.basic)}", fontSize = 12.sp, maxLines = 1)
                            }
                            Button(
                                onClick = { onSelectForCalc(item, true) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Incl: ${formatInr(item.mrp)}", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. UNIT CONVERTER SCREEN
// ==========================================
@Composable
fun UnitConverterScreen() {
    val units = listOf(
        Triple("MM", "Millimeters (mm)", 1.0),
        Triple("INCH", "Inches (in)", 25.4),
        Triple("CM", "Centimeters (cm)", 10.0),
        Triple("FEET", "Feet (ft)", 304.8)
    )

    var values by remember { mutableStateOf(units.associate { it.first to "" }) }
    var activeUnit by remember { mutableStateOf<String?>(null) }
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    fun onUnitChange(code: String, rawInput: String) {
        val clean = rawInput.filter { it.isDigit() || it == '.' }
        if (clean.count { it == '.' } > 1) return

        activeUnit = code
        if (clean.isEmpty()) {
            values = units.associate { it.first to "" }
            activeUnit = null
            return
        }

        val inputVal = clean.toDoubleOrNull()
        if (inputVal == null) {
            values = values.toMutableMap().apply { put(code, clean) }
            return
        }

        val factorToMm = units.first { it.first == code }.third
        val mmValue = inputVal * factorToMm

        values = units.associate { (uCode, _, uFactor) ->
            if (uCode == code) {
                uCode to clean
            } else {
                uCode to fmtNum(mmValue / uFactor)
            }
        }
    }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Enter a value in any unit below — the other three convert automatically.",
            color = sub,
            fontSize = 14.sp
        )

        units.forEach { (code, label, _) ->
            val isComputed = activeUnit != null && activeUnit != code && values[code]!!.isNotEmpty()
            OutlinedTextField(
                value = values[code]!!,
                onValueChange = { onUnitChange(code, it) },
                label = { Text(label) },
                suffix = { Text(code.lowercase()) },
                supportingText = if (isComputed) { { Text("Converted automatically") } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = if (isComputed)
                        MaterialTheme.colorScheme.secondary
                    else
                        MaterialTheme.colorScheme.outline
                )
            )
        }

        OutlinedButton(
            onClick = {
                values = units.associate { it.first to "" }
                activeUnit = null
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Clear all")
        }
    }
}

// ==========================================
// 6. STANDARD CALCULATOR SCREEN
// ==========================================
@Composable
fun CalcScreen() {
    var disp by remember { mutableStateOf("0") }
    var acc by remember { mutableStateOf<Double?>(null) }
    var op by remember { mutableStateOf<Char?>(null) }
    var fresh by remember { mutableStateOf(true) }

    fun num() = disp.toDoubleOrNull() ?: 0.0
    fun calc(a: Double, o: Char, b: Double) = when (o) {
        '+' -> a + b; '−' -> a - b; '×' -> a * b
        else -> if (b == 0.0) Double.NaN else a / b
    }
    fun show(x: Double) = if (x.isNaN() || x.isInfinite()) "Error" else fmtNum(x)

    fun press(k: String) {
        if (disp == "Error") { disp = "0"; acc = null; op = null; fresh = true; if (k == "AC") return }
        when (k) {
            "AC" -> { disp = "0"; acc = null; op = null; fresh = true }
            "⌫" -> if (!fresh) disp = if (disp.length <= 1 || (disp.length == 2 && disp[0] == '-')) "0" else disp.dropLast(1)
            "±" -> if (disp != "0") disp = if (disp.startsWith("-")) disp.drop(1) else "-$disp"
            "%" -> {
                val a = acc; val v = num()
                disp = show(if (a != null && (op == '+' || op == '−')) a * v / 100 else v / 100); fresh = true
            }
            "." -> if (fresh) { disp = "0."; fresh = false } else if ('.' !in disp) disp += "."
            "+", "−", "×", "÷" -> {
                val a = acc; val o = op
                if (a != null && o != null && !fresh) {
                    val r = calc(a, o, num()); disp = show(r); acc = if (r.isNaN() || r.isInfinite()) null else r
                } else acc = num()
                op = k[0]; fresh = true
            }
            "=" -> {
                val a = acc; val o = op
                if (a != null && o != null) { disp = show(calc(a, o, num())); acc = null; op = null; fresh = true }
            }
            else -> {
                if (!fresh && disp.length >= 15) return
                if (fresh) { disp = k; fresh = false } else disp = if (disp == "0") k else disp + k
            }
        }
    }

    val rows = listOf(listOf("AC", "±", "%", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("⌫", "0", ".", "="))
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Card(
            Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                AnimatedContent(
                    targetState = if (acc != null && op != null) "${fmtNum(acc!!)} $op" else "",
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "calc_expr"
                ) { expr ->
                    Text(expr, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(4.dp))
                val targetSize by animateFloatAsState(
                    targetValue = if (disp.length > 11) 34f else 54f,
                    animationSpec = tween(160),
                    label = "calc_font_size"
                )
                AnimatedContent(
                    targetState = disp,
                    transitionSpec = {
                        (fadeIn(tween(110)) + slideInVertically(tween(120)) { it / 6 }) togetherWith
                            fadeOut(tween(80))
                    },
                    label = "calc_disp"
                ) { txt ->
                    Text(
                        txt,
                        fontSize = targetSize.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                r.forEach { k -> CalcKey(k, Modifier.weight(1f)) { press(k) } }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun CalcKey(k: String, m: Modifier, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "calc_key_scale"
    )
    val mod = m
        .height(64.dp)
        .scale(scale)
    val isOp = k in listOf("÷", "×", "−", "+", "=")
    if (isOp)
        Button(
            onClick = onClick,
            modifier = mod,
            shape = RoundedCornerShape(16.dp),
            interactionSource = interactionSource,
            contentPadding = PaddingValues(0.dp)
        ) { Text(k, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
    else
        FilledTonalButton(
            onClick = onClick,
            modifier = mod,
            shape = RoundedCornerShape(16.dp),
            interactionSource = interactionSource,
            contentPadding = PaddingValues(0.dp)
        ) { Text(k, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
}
