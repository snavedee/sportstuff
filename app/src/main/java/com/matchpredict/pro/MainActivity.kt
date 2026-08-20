package com.matchpredict.pro

import PredictionCategory
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.facebook.ads.AudienceNetworkAds
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.messaging.FirebaseMessaging
import java.util.*

class MainActivity : ComponentActivity() {
    private var deepLinkRoute by mutableStateOf<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        FirebaseApp.initializeApp(this)
        Firebase.firestore.firestoreSettings = firestoreSettings {
            isPersistenceEnabled = true
        }

        // ✅ Test device IDs — debug builds only, never ships to production
        if (BuildConfig.DEBUG) {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf("E7A036769BE7B490E7FBE7E23DD80930"))
                    .build()
            )
        }

        MobileAds.initialize(this) { initStatus ->
            initStatus.adapterStatusMap.forEach { (adapter, status) ->
                AppLogger.d("AdMobInit", "$adapter → ${status.initializationState} | ${status.description}")
            }
        }

        AudienceNetworkAds.initialize(this)

        // ✅ Facebook test device — debug builds only
        if (BuildConfig.DEBUG) {
            com.facebook.ads.AdSettings.addTestDevice("cc513b28-9161-4e4b-a432-8b9853b624ad")
        }

        val topics = listOf("overunder", "btts", "homewindraw", "doublechance", "combo", "safe2plus")
        topics.forEach { topic ->
            FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnSuccessListener {
                    AppLogger.d("MatchPredict", "Subscribed to $topic")
                }
                .addOnFailureListener { e ->
                    AppLogger.e("MatchPredict", "Failed to subscribe to $topic: ${e.message}", e)
                }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (!granted) AppLogger.w("MainActivity", "Notification permission denied")
                }.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        deepLinkRoute = getDeepLinkFromIntent(intent)

        setContent {
            MatchPredictAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(initialDeepLink = deepLinkRoute)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkRoute = getDeepLinkFromIntent(intent)
    }

    private fun getDeepLinkFromIntent(intent: Intent?): String? {
        val category = intent?.getStringExtra("category") ?: return null
        val safeCategory = category.replace("/", "_")
        return "predictions/$safeCategory"
    }
}

@Composable
fun MatchPredictAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}

@Composable
fun AdMobBanner(
    modifier: Modifier = Modifier,
    adSize: AdSize = AdSize.BANNER
) {
    val context = LocalContext.current
    val adUnitId = if (BuildConfig.DEBUG)
        "ca-app-pub-3940256099942544/6300978111"
    else
        "ca-app-pub-3399807196091632/4719511961"

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(adSize)
                this.adUnitId = adUnitId
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(initialDeepLink: String? = null) {
    val navController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(initialDeepLink) {
        if (initialDeepLink != null) {
            navController.navigate(initialDeepLink) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val categories = remember {
        listOf(
            PredictionCategory("Over/Under", Icons.Default.TrendingUp),
            PredictionCategory("BTTS", Icons.Default.SportsSoccer),
            PredictionCategory("Home Win Draw", Icons.Default.Home),
            PredictionCategory("Combo", Icons.Default.GridOn),
            PredictionCategory("Double Chance", Icons.Default.Shield),
            PredictionCategory("Safe 2+", Icons.Default.Security)
        )
    }

    NavHost(navController = navController, startDestination = "disclaimer") {
        composable("disclaimer") {
            DisclaimerScreen(
                onAccept = {
                    navController.navigate("categories") {
                        popUpTo("disclaimer") { inclusive = true }
                    }
                }
            )
        }

        composable("categories") {
            val adViewModel: AdViewModel = viewModel()
            val predictionViewModel: PredictionViewModel = viewModel(
                factory = PredictionViewModelFactory(PredictionRepository.getInstance())
            )

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("MatchPredict Pro") },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            titleContentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        actions = {
                            IconButton(onClick = {
                                val shareText = "Discover MatchPredict Pro for expert sports predictions! Download now: https://play.google.com/store/apps/details?id=com.matchpredict.pro"
                                val shareIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share MatchPredict"))
                                AppLogger.d("MainActivity", "Share intent triggered")
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share App",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                CategoryGridScreen(
                    categories = categories,
                    onCategoryClick = { category ->
                        AppLogger.d("MainActivity", "Category clicked: ${category.title}")
                    },
                    navController = navController,
                    adViewModel = adViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }

        composable("predictions/{category}?premium={premium}") { backStackEntry ->
            val category = backStackEntry.arguments?.getString("category")?.replace("_", "/") ?: "Unknown"
            val premium = backStackEntry.arguments?.getString("premium")?.toBoolean() ?: false

            val viewModel: PredictionViewModel = viewModel(
                factory = PredictionViewModelFactory(PredictionRepository.getInstance())
            )

            PredictionGridScreen(
                categoryName = category,
                premium = premium,
                viewModel = viewModel,
                navController = navController
            )
        }

        composable("detail/{matchCode}") { backStackEntry ->
            val matchCode = backStackEntry.arguments?.getString("matchCode") ?: "Unknown"
            DetailScreen(matchCode = matchCode, navController = navController)
        }
    }
}

@Composable
fun DisclaimerScreen(onAccept: () -> Unit) {
    val context = LocalContext.current
    var showConsentDialog by remember { mutableStateOf(true) }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("Data Usage Consent") },
            text = { Text("We use Firebase Analytics and Cloud Messaging to improve the app and send notifications. Do you consent?") },
            confirmButton = {
                Button(onClick = {
                    FirebaseAnalytics.getInstance(context).setAnalyticsCollectionEnabled(true)
                    showConsentDialog = false
                    onAccept()
                }) { Text("Accept") }
            },
            dismissButton = {
                Button(onClick = { showConsentDialog = false }) { Text("Decline") }
            }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Disclaimer",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "MatchPredict Pro provides sports analysis for entertainment purposes only.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onAccept) { Text("Accept") }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Privacy Policy",
                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.primary),
                modifier = Modifier.clickable {
                    val url = "https://matchpredictionsproplan.blogspot.com/2025/06/match-predictons-pro.html"
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                    AppLogger.d("MainActivity", "Privacy policy clicked")
                }
            )
        }
    }
}

@Composable
fun CategoryGridScreen(
    categories: List<PredictionCategory>,
    onCategoryClick: (PredictionCategory) -> Unit,
    navController: NavHostController,
    modifier: Modifier = Modifier,
    adViewModel: AdViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity

    // Banner – keep only one, at the very bottom
    val adView = remember {
        AdView(context).apply {
            adUnitId = if (BuildConfig.DEBUG)
                "ca-app-pub-3940256099942544/6300978111"
            else
                "ca-app-pub-3399807196091632/4719511961"
            setAdSize(AdSize.BANNER)
            adListener = object : com.google.android.gms.ads.AdListener() {
                override fun onAdLoaded() {
                    AppLogger.d("AdMob", "Banner loaded ✅")
                }
                override fun onAdFailedToLoad(err: com.google.android.gms.ads.LoadAdError) {
                    AppLogger.e("AdMob", "Banner failed — code: ${err.code}, msg: ${err.message}")
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(Unit) {
        onDispose { adView.destroy() }
    }

    // Preload interstitial only
    LaunchedEffect(Unit) {
        adViewModel.loadInterstitial(context)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .weight(1f)
                .padding(8.dp),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(categories) { category ->
                CategoryItem(
                    category = category,
                    onClick = {
                        AppLogger.d("CategoryGridScreen", "Category clicked: ${category.title}")

                        val isPremiumCategory = category.title.contains("Combo", ignoreCase = true) ||
                                category.title.contains("Double Chance", ignoreCase = true)

                        // All categories now use interstitial (or navigate directly)
                        adViewModel.showInterstitial(activity) {
                            val safeName = category.title.replace("/", "_")
                            val route = if (isPremiumCategory) {
                                "predictions/$safeName?premium=true"
                            } else {
                                "predictions/$safeName"
                            }
                            navController.navigate(route)
                        }

                        onCategoryClick(category)
                    }
                )
            }
        }

        // Single banner at bottom
        AndroidView(
            factory = { adView },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
fun CategoryItem(category: PredictionCategory, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C2C))
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = category.title,
                modifier = Modifier.size(48.dp),
                tint = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PredictionGridScreen(
    categoryName: String,
    premium: Boolean = false,
    viewModel: PredictionViewModel,
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle(
        lifecycleOwner = lifecycleOwner,
        minActiveState = Lifecycle.State.STARTED
    )

    val predictions = uiState.predictions[categoryName] ?: emptyList()
    val tabTitles = listOf("Yesterday", "Today")
    var selectedTab by remember { mutableStateOf(1) }

    fun getDayRange(offsetDays: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        val start = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis
        return start to end
    }

    val (start, end) = when (selectedTab) {
        0 -> getDayRange(-1)
        1 -> getDayRange(0)
        else -> 0L to 0L
    }

    val filtered = predictions.filter { pred ->
        pred.date?.time?.let { t -> t in start..end } ?: false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(categoryName) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(modifier = modifier.padding(innerPadding).fillMaxSize()) {
            if (premium) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF4CAF50).copy(alpha = 0.15f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Verified, null, tint = Color(0xFF4CAF50))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Premium Mode Unlocked ✨",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.error != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(uiState.error ?: "Unknown error", color = MaterialTheme.colorScheme.error)
                    }
                }

                filtered.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No ${tabTitles[selectedTab].lowercase()} predictions for $categoryName")
                    }
                }

                else -> {
                    Text(
                        text = "${tabTitles[selectedTab]}'s Predictions",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(1),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered.size) { index ->
                            val pred = filtered[index]

                            PredictionItem(
                                prediction = pred,
                                showResult = selectedTab == 0,
                                onClick = {
                                    val code = pred.teams.replace(" vs ", "_")
                                    navController.navigate("detail/$code")
                                }
                            )
                            // Native ads completely removed
                        }
                    }

                    // Single banner at the very bottom
                    AdMobBanner(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PredictionItem(
    prediction: MatchPrediction,
    showResult: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            val (home, away) = prediction.teams.split(" vs ")
                .let { if (it.size == 2) it[0] to it[1] else "Unknown" to "Unknown" }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SportsSoccer, contentDescription = "$home Logo", modifier = Modifier.size(24.dp))
                Text(home, modifier = Modifier.weight(1f).padding(start = 8.dp))
                Text(away, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Icon(Icons.Default.SportsSoccer, contentDescription = "$away Logo", modifier = Modifier.size(24.dp))
            }

            Text("Category: ${prediction.category}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            Text("Prediction: ${prediction.tip}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Result: ${if (showResult) prediction.result ?: "N/A" else "Pending"}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (showResult) Text(
                    when (prediction.result?.lowercase()) {
                        "won" -> "✅"
                        "lost" -> "❌"
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(matchCode: String, navController: NavHostController) {
    val viewModel: PredictionViewModel = viewModel(
        factory = PredictionViewModelFactory(PredictionRepository.getInstance())
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle(
        lifecycleOwner = lifecycleOwner,
        minActiveState = Lifecycle.State.STARTED
    )
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val prediction by remember(matchCode, uiState.predictions) {
        derivedStateOf<MatchPrediction?> {
            val key = matchCode.trim()
            uiState.predictions.values
                .flatten()
                .find { it.teams.replace(" vs ", "_") == key }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Match Insight") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (prediction == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Match insight not available", color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "For entertainment only. Not professional advice. 18+.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            prediction?.teams?.replace(" vs ", "\nvs\n") ?: "Loading match...",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        prediction?.date?.let { date ->
                            Spacer(Modifier.height(8.dp))
                            val formatter = remember {
                                java.text.SimpleDateFormat("EEE, dd MMM yyyy • HH:mm", Locale.getDefault()).apply {
                                    timeZone = TimeZone.getTimeZone("UTC")
                                }
                            }
                            Text(
                                formatter.format(date),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E8))
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Statistical Insight", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.SportsSoccer, null, tint = Color(0xFF2E7D32), modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                prediction?.tip ?: "—",
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF2E7D32)
                            )
                        }
                        Text(
                            "Category: ${prediction?.category ?: "—"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Text(
                            "Source: MatchPredict Pro Analyst",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray
                        )
                    }
                }
            }

            item {
                val result = prediction?.result?.lowercase()
                val (label, color, emoji) = when (result) {
                    "won" -> Triple("Correct", Color(0xFF4CAF50), "✅")
                    "lost" -> Triple("Incorrect", Color(0xFFE53935), "❌")
                    else -> Triple("Pending", Color(0xFFFFA000), "⏳")
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(emoji, fontSize = 40.sp)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            "Outcome: $label",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = color
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val teams = prediction?.teams ?: "Unknown Match"
                        val tip = prediction?.tip ?: "—"
                        val resultText = prediction?.result?.takeIf { it != "Pending" }
                            ?.replaceFirstChar { it.uppercase() }
                            ?: "Match in progress"

                        val share = """
                            MatchPredict Pro: Sports Insight
                            $teams
                            Insight: $tip
                            Outcome: $resultText
                            
                            Explore more insights:
                            https://play.google.com/store/apps/details?id=com.matchpredict.pro
                        """.trimIndent()

                        val intent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, share)
                            type = "text/plain"
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, "Share via"))
                        } catch (e: Exception) {
                            AppLogger.e("DetailScreen", "Share failed", e)
                            Toast.makeText(context, "No app found to share", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.Share, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Share Insight")
                }
            }

            item {
                val telegramUrl = "https://t.me/MatchPredictionsPro3".trim()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(telegramUrl)).apply {
                                    setPackage("org.telegram.messenger")
                                }
                                if (intent.resolveActivity(context.packageManager) != null) {
                                    context.startActivity(intent)
                                } else {
                                    uriHandler.openUri(telegramUrl)
                                }
                            } catch (e: Exception) {
                                AppLogger.e("DetailScreen", "Telegram open failed", e)
                                Toast.makeText(context, "Telegram app not found", Toast.LENGTH_SHORT).show()
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Send, null, tint = Color(0xFF0088CC), modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                "Daily Match Insights",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF1565C0)
                            )
                            Text(
                                "Join our community for updates",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "All insights are generated for entertainment purposes only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}