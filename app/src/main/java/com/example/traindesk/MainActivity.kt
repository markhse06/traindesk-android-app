package com.example.traindesk

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.traindesk.data.local.ClientEntity
import com.example.traindesk.data.local.WorkoutEntity
import com.example.traindesk.data.local.WorkoutPackageEntity
import com.example.traindesk.data.network.CreateWorkoutRequest
import com.example.traindesk.data.network.LoginRequest
import com.example.traindesk.data.network.ProfileResponse
import com.example.traindesk.data.network.RegisterRequest
import com.example.traindesk.data.network.ReportSummaryResponse
import com.example.traindesk.data.network.UpdateClientRequest
import com.example.traindesk.data.network.UpdateWorkoutRequest
import com.example.traindesk.ui.theme.TraindeskandroidappTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = getSharedPreferences("traindesk_ui", MODE_PRIVATE)
            var darkTheme by remember { mutableStateOf(prefs.getBoolean("dark_theme", true)) }
            TraindeskandroidappTheme(darkTheme = darkTheme) {
                TrainDeskApp(
                    container = (application as TrainDeskApplication).container,
                    darkTheme = darkTheme,
                    onThemeChange = {
                        darkTheme = it
                        prefs.edit().putBoolean("dark_theme", it).apply()
                    }
                )
            }
        }
    }
}

private enum class MainTab(val title: String, val icon: String) {
    Workouts("Тренировки", "≡"),
    Clients("Клиенты", "⌕"),
    Reports("Отчеты", "◔"),
    User("Профиль", "●")
}

private val workoutTypes = listOf("strength", "cardio", "stretch", "functional")
private val workoutStatuses = listOf("planned", "completed", "cancelled")

@Composable
private fun TrainDeskApp(container: AppContainer, darkTheme: Boolean, onThemeChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authorized by remember { mutableStateOf(container.tokenManager.isAuthorized()) }

    if (authorized) {
        MainShell(
            container = container,
            initialOffline = !context.hasNetwork(),
            darkTheme = darkTheme,
            onThemeChange = onThemeChange,
            onLogout = {
                scope.launch {
                    container.userRepository.logout()
                    authorized = false
                }
            }
        )
    } else {
        AuthScreen(container = container, onAuthorized = { authorized = true })
    }
}

@Composable
private fun AuthScreen(container: AppContainer, onAuthorized: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var trainerName by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    LoadingOverlay(loading = loading) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "TrainDesk",
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.height(16.dp))
                Text("TrainDesk", style = MaterialTheme.typography.headlineLarge)
                Text(
                    if (isLogin) "Вход в аккаунт тренера" else "Регистрация тренера",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(28.dp))
                SegmentedChoice(
                    first = "Войти",
                    second = "Регистрация",
                    firstSelected = isLogin,
                    onFirst = { isLogin = true; message = null },
                    onSecond = { isLogin = false; message = null }
                )
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text("Пароль") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isLogin) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        trainerName,
                        { trainerName = it },
                        label = { Text("ФИО тренера") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        code,
                        { code = it },
                        label = { Text("Код подтверждения") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                message?.let {
                    Spacer(Modifier.height(12.dp))
                    ErrorNotice(it)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            loading = true
                            if (isLogin) {
                                val result = container.userRepository.login(LoginRequest(email.trim(), password))
                                loading = false
                                if (result.isSuccess) {
                                    onAuthorized()
                                } else {
                                    message = result.exceptionOrNull().toUiMessage("Не удалось войти.")
                                }
                            } else {
                                try {
                                    val response = container.userRepository.register(
                                        RegisterRequest(email.trim(), password, trainerName.trim())
                                    )
                                    loading = false
                                    message = if (response.isSuccessful) {
                                        "Код отправлен на почту. Введите его и подтвердите email."
                                    } else {
                                        response.code().toAuthMessage()
                                    }
                                } catch (e: Exception) {
                                    loading = false
                                    message = e.toUiMessage("Не удалось зарегистрироваться.")
                                }
                            }
                        }
                    }
                ) {
                    Text(if (isLogin) "Войти" else "Зарегистрироваться")
                }
                if (!isLogin) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                loading = true
                                try {
                                    val response = container.userRepository.verifyEmail(email.trim(), code.trim())
                                    if (response.isSuccessful) {
                                        val loginResult = container.userRepository.login(LoginRequest(email.trim(), password))
                                        loading = false
                                        if (loginResult.isSuccess) {
                                            onAuthorized()
                                        } else {
                                            message = "Email подтвержден, но войти автоматически не удалось. Попробуйте войти вручную."
                                            isLogin = true
                                        }
                                    } else {
                                        loading = false
                                        message = response.code().toVerifyEmailMessage()
                                    }
                                } catch (e: Exception) {
                                    loading = false
                                    message = e.toUiMessage("Не удалось подтвердить email.")
                                }
                            }
                        }
                    ) {
                        Text("Подтвердить email")
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    container: AppContainer,
    initialOffline: Boolean,
    darkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(MainTab.Workouts) }
    var loading by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(initialOffline) }
    var clients by remember { mutableStateOf<List<ClientEntity>>(emptyList()) }
    var workouts by remember { mutableStateOf<List<WorkoutEntity>>(emptyList()) }
    var packages by remember { mutableStateOf<Map<String, List<WorkoutPackageEntity>>>(emptyMap()) }
    var profile by remember { mutableStateOf<ProfileResponse?>(null) }
    var report by remember { mutableStateOf<ReportSummaryResponse?>(null) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var reportMonth by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    fun showSuccess(message: String) {
        successMessage = message
        errorMessage = null
    }

    fun refreshAll(force: Boolean = true) {
        scope.launch {
            val hasNetwork = context.hasNetwork()
            offline = !hasNetwork
            loading = true
            errorMessage = null
            try {
                if (hasNetwork) {
                    container.clientRepository.syncPendingChanges()
                    container.workoutRepository.syncPendingChanges()
                }
                clients = container.clientRepository.getClients(force && hasNetwork)
                workouts = container.workoutRepository.getWorkouts(force && hasNetwork)
                packages = clients.associate { client ->
                    client.id to container.workoutRepository.getActivePackages(client.id, force && hasNetwork).getOrDefault(emptyList())
                }
                if (hasNetwork) {
                    val profileResponse = container.userRepository.getProfile()
                    if (profileResponse.isSuccessful) {
                        profile = profileResponse.body()
                    }
                    report = container.reportRepository.getSummary(
                        reportMonth.toPeriodStart(),
                        reportMonth.toPeriodEnd()
                    ).getOrNull()
                }
            } catch (e: Exception) {
                errorMessage = e.toUiMessage("Не удалось синхронизировать данные.")
            }
            offline = !context.hasNetwork()
            loading = false
        }
    }

    LaunchedEffect(Unit) { refreshAll(force = true) }
    LaunchedEffect(successMessage) {
        if (successMessage != null) {
            delay(2400)
            successMessage = null
        }
    }
    DisposableEffect(Unit) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch {
                    offline = false
                    refreshAll(force = true)
                }
            }

            override fun onLost(network: Network) {
                scope.launch {
                    offline = !context.hasNetwork()
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        manager.registerNetworkCallback(request, callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    LaunchedEffect(reportMonth) {
        if (context.hasNetwork()) {
            report = container.reportRepository.getSummary(
                reportMonth.toPeriodStart(),
                reportMonth.toPeriodEnd()
            ).getOrNull()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 0.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.icon, fontWeight = FontWeight.Bold) },
                            label = { Text(tab.title, maxLines = 1) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pullDownToRefresh(enabled = !loading) { refreshAll(force = true) }
            ) {
                if (offline) OfflineBanner()
                errorMessage?.let {
                    ErrorNotice(
                        text = it,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                successMessage?.let {
                    SuccessNotice(
                        text = it,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                when (selectedTab) {
                    MainTab.Workouts -> WorkoutsScreen(
                        selectedDate = selectedDate,
                        onDateChange = { selectedDate = it },
                        workouts = workouts,
                        clients = clients,
                        packages = packages,
                        onCreate = { request ->
                            scope.launch {
                                loading = true
                                val result = container.workoutRepository.createWorkout(request)
                                errorMessage = result.exceptionOrNull().toNullableUiMessage()
                                if (result.isSuccess) showSuccess("Тренировка сохранена")
                                val forceRefresh = context.hasNetwork()
                                workouts = container.workoutRepository.getWorkouts(forceUpdate = forceRefresh)
                                if (request.packageId != null) {
                                    clients = container.clientRepository.getClients(forceUpdate = forceRefresh)
                                    packages = clients.associate { client ->
                                        client.id to container.workoutRepository.getActivePackages(client.id, forceRefresh).getOrDefault(emptyList())
                                    }
                                }
                                loading = false
                            }
                        },
                        onUpdate = { id, request ->
                            scope.launch {
                                loading = true
                                val result = container.workoutRepository.updateWorkout(id, request)
                                errorMessage = result.exceptionOrNull().toNullableUiMessage()
                                if (result.isSuccess) showSuccess("Тренировка обновлена")
                                val forceRefresh = context.hasNetwork()
                                workouts = container.workoutRepository.getWorkouts(forceUpdate = forceRefresh)
                                clients = container.clientRepository.getClients(forceUpdate = forceRefresh)
                                packages = clients.associate { client ->
                                    client.id to container.workoutRepository.getActivePackages(client.id, forceRefresh).getOrDefault(emptyList())
                                }
                                loading = false
                            }
                        }
                    )
                    MainTab.Clients -> ClientsScreen(
                        clients = clients,
                        workouts = workouts,
                        packages = packages,
                        onCreate = { firstName, lastName, phone, height, weight, goal ->
                            scope.launch {
                                loading = true
                                val result = container.clientRepository.createClient(firstName, lastName, phone, height, weight, goal)
                                errorMessage = result.exceptionOrNull().toNullableUiMessage()
                                if (result.isSuccess) showSuccess("Клиент сохранен")
                                clients = container.clientRepository.getClients(forceUpdate = false)
                                loading = false
                            }
                        },
                        onCreatePackage = { clientId, totalCount, price ->
                            scope.launch {
                                loading = true
                                val result = container.workoutRepository.createPackage(clientId, totalCount, price)
                                errorMessage = result.exceptionOrNull().toNullableUiMessage()
                                if (result.isSuccess) showSuccess("Блок сохранен")
                                packages = clients.associate { client ->
                                    client.id to container.workoutRepository.getActivePackages(client.id, true).getOrDefault(emptyList())
                                }
                                clients = container.clientRepository.getClients(forceUpdate = true)
                                loading = false
                            }
                        },
                        onUpdate = { id, request ->
                            scope.launch {
                                loading = true
                                val result = container.clientRepository.updateClient(id, request)
                                errorMessage = result.exceptionOrNull().toNullableUiMessage()
                                if (result.isSuccess) showSuccess("Клиент обновлен")
                                clients = container.clientRepository.getClients(forceUpdate = false)
                                loading = false
                            }
                        }
                    )
                    MainTab.Reports -> ReportsScreen(
                        month = reportMonth,
                        report = report,
                        onMonthChange = { reportMonth = it }
                    )
                    MainTab.User -> UserScreen(
                        profile = profile,
                        darkTheme = darkTheme,
                        onThemeChange = onThemeChange,
                        onChangePassword = { oldPassword, newPassword ->
                            scope.launch {
                                loading = true
                                try {
                                    val response = container.userRepository.changePassword(oldPassword, newPassword)
                                    errorMessage = if (response.isSuccessful) null else response.code().toChangePasswordMessage()
                                    if (response.isSuccessful) showSuccess("Пароль изменен")
                                } catch (e: Exception) {
                                    errorMessage = e.toUiMessage("Не удалось изменить пароль.")
                                }
                                loading = false
                            }
                        },
                        onLogout = onLogout
                    )
                }
            }
        }
        if (loading) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 92.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 8.dp
            ) {
                CircularProgressIndicator(modifier = Modifier.padding(12.dp).size(28.dp))
            }
        }
    }
}

@Composable
private fun WorkoutsScreen(
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    workouts: List<WorkoutEntity>,
    clients: List<ClientEntity>,
    packages: Map<String, List<WorkoutPackageEntity>>,
    onCreate: (CreateWorkoutRequest) -> Unit,
    onUpdate: (String, UpdateWorkoutRequest) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var showDateJump by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WorkoutEntity?>(null) }
    val visibleGroups = workouts
        .filter { it.dateTime.toLocalDateKey() >= selectedDate.toString() }
        .sortedBy { it.dateTime.toLocalSortKey() }
        .groupBy { it.dateTime.toLocalDateKey() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Header("Тренировки", "С ${selectedDate.format(DateTimeFormatter.ofPattern("d MMMM", Locale("ru")))}")
                    }
                    OutlinedButton(onClick = { showDateJump = true }) {
                        Text(selectedDate.format(DateTimeFormatter.ofPattern("dd.MM")))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (visibleGroups.isEmpty()) {
                item { EmptyState("На выбранную дату тренировок нет", "Нажмите +, чтобы добавить занятие.") }
            } else {
                visibleGroups.forEach { (date, groupWorkouts) ->
                    item(key = "date_$date") {
                        SectionTitle(date.toDisplayDate())
                    }
                    items(groupWorkouts, key = { it.id }) { workout ->
                        WorkoutCard(
                            workout = workout,
                            clients = clients,
                            packages = packages,
                            onEdit = { editing = workout }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        FloatingActionButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            shape = CircleShape,
            onClick = { showCreate = true }
        ) {
            Text("+", style = MaterialTheme.typography.headlineMedium)
        }
    }

    if (showCreate) {
        WorkoutDialog(
            clients = clients,
            packages = packages,
            initial = null,
            onDismiss = { showCreate = false },
            onSave = {
                showCreate = false
                onCreate(it)
            }
        )
    }
    editing?.let { workout ->
        WorkoutDialog(
            clients = clients,
            packages = packages,
            initial = workout,
            onDismiss = { editing = null },
            onSaveUpdate = {
                editing = null
                onUpdate(workout.id, it)
            }
        )
    }
    if (showDateJump) {
        DateJumpDialog(
            initial = selectedDate,
            onDismiss = { showDateJump = false },
            onSelect = {
                showDateJump = false
                onDateChange(it)
            }
        )
    }
}

@Composable
private fun WorkoutCard(
    workout: WorkoutEntity,
    clients: List<ClientEntity>,
    packages: Map<String, List<WorkoutPackageEntity>>,
    onEdit: () -> Unit
) {
    val workoutClients = workout.clientIds.toIdList().mapNotNull { id -> clients.firstOrNull { it.id == id } }
    val clientNames = workoutClients.joinToString { "${it.lastName} ${it.firstName}" }.ifBlank { "Клиент не найден" }
    val isGroup = workoutClients.size > 1
    val packageLeftSessions = workout.packageId?.let { packageId ->
        packages.values.flatten().firstOrNull { it.id == packageId }?.let { pkg ->
            pkg.totalCount - pkg.usedCount
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimePill(workout.dateTime.toDisplayTime())
                        Text(
                            workout.status.toUiStatus(),
                            modifier = Modifier.padding(start = 10.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(clientNames, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${workout.type.toUiWorkoutType()} • ${if (isGroup) "групповая" else "индивидуальная"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onEdit) { Text("Изм.") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("${workout.durationMin} мин") })
                AssistChip(onClick = {}, label = { Text("${workout.price.formatMoney()} ₽") })
                if (packageLeftSessions != null) {
                    AssistChip(onClick = {}, label = { Text("Осталось $packageLeftSessions тренировок из блока") })
                }
            }
            if (workout.notes.isNotBlank()) {
                Text(workout.notes, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ClientsScreen(
    clients: List<ClientEntity>,
    workouts: List<WorkoutEntity>,
    packages: Map<String, List<WorkoutPackageEntity>>,
    onCreate: (String, String, String, Double, Double, String) -> Unit,
    onCreatePackage: (String, Int, Double) -> Unit,
    onUpdate: (String, UpdateClientRequest) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ClientEntity?>(null) }
    val filtered = clients.filter {
        "${it.lastName} ${it.firstName} ${it.phone} ${it.goal}".contains(query, ignoreCase = true)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(18.dp))
                Header("Клиенты", "База клиентов и прогресс")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Поиск") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            if (filtered.isEmpty()) {
                item { EmptyState("Клиенты не найдены", "Добавьте первого клиента через кнопку +.") }
            } else {
                items(filtered, key = { it.id }) { client ->
                    ClientCard(
                        client = client,
                        activePackages = packages[client.id].orEmpty(),
                        onClick = { selected = client }
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        FloatingActionButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            shape = CircleShape,
            onClick = { showCreate = true }
        ) {
            Text("+", style = MaterialTheme.typography.headlineMedium)
        }
    }

    if (showCreate) {
        ClientDialog(
            initial = null,
            onDismiss = { showCreate = false },
            onSave = {
                showCreate = false
                onCreate(it.firstName, it.lastName, it.phone, it.height, it.weight, it.goal)
            }
        )
    }
    selected?.let { client ->
        ClientDetailsDialog(
            client = client,
            workouts = workouts.filter { it.clientIds.toIdList().contains(client.id) },
            activePackages = packages[client.id].orEmpty(),
            onDismiss = { selected = null },
            onCreatePackage = { totalCount, price -> onCreatePackage(client.id, totalCount, price) },
            onSave = {
                selected = null
                onUpdate(client.id, it)
            }
        )
    }
}

@Composable
private fun ClientCard(client: ClientEntity, activePackages: List<WorkoutPackageEntity>, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar("${client.lastName.take(1)}${client.firstName.take(1)}")
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("${client.lastName} ${client.firstName}", style = MaterialTheme.typography.titleMedium)
                    Text(client.phone.ifBlank { "Телефон не указан" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(client.goal.ifBlank { "Цель не указана" }, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("${client.height.formatShort()} см") })
                AssistChip(onClick = {}, label = { Text("${client.weight.formatShort()} кг") })
                AssistChip(onClick = {}, label = { Text("Всего: ${client.totalSessions}") })
            }
            if (activePackages.isNotEmpty()) {
                val left = activePackages.sumOf { it.totalCount - it.usedCount }
                AssistChip(onClick = {}, label = { Text("Активные блоки: ${activePackages.size}, осталось $left") })
            }
        }
    }
}

@Composable
private fun ReportsScreen(month: LocalDate, report: ReportSummaryResponse?, onMonthChange: (LocalDate) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Header("Отчеты", "")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onMonthChange(month.minusMonths(1)) }) { Text("<") }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(onClick = { onMonthChange(month.plusMonths(1)) }) { Text(">") }
            }
        }
        if (report == null) {
            item { EmptyState("Отчет пока недоступен", "Данные появятся после синхронизации с сервером.") }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Тренировки", report.totalWorkouts.toString(), Modifier.weight(1f))
                    MetricCard("Выручка", "${report.totalRevenue.formatMoney()} ₽", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Минуты", report.totalDurationMin.toString(), Modifier.weight(1f))
                    MetricCard("Клиенты", report.activeClients.toString(), Modifier.weight(1f))
                }
            }
            item { SectionTitle("По видам тренировок") }
            items(report.byType) {
                InfoRow(it.type.toUiWorkoutType(), "${it.count} • ${it.totalRevenue.formatMoney()} ₽")
            }
            item { SectionTitle("По клиентам") }
            items(report.byClient) {
                InfoRow("${it.lastName} ${it.firstName}", "${it.workoutCount} • ${it.totalDurationMin} мин")
            }
        }
    }
}

@Composable
private fun UserScreen(
    profile: ProfileResponse?,
    darkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onChangePassword: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    var showPasswordDialog by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Header("Пользователь", "Профиль и настройки")
        }
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "TrainDesk",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Avatar((profile?.trainerName ?: "T").take(2).uppercase())
                    Text(profile?.trainerName ?: "Тренер", style = MaterialTheme.typography.titleLarge)
                    Text(profile?.email ?: "Email не загружен", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Темная тема", fontWeight = FontWeight.Bold)
                        Text("Переключение оформления", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onThemeChange)
                }
            }
        }
        item { SettingsCard("Настройки профиля", "Имя тренера и данные профиля") }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPasswordDialog = true },
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Изменить пароль", fontWeight = FontWeight.Bold)
                    Text("Обновление пароля аккаунта", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Выйти") }
        }
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSave = { oldPassword, newPassword ->
                showPasswordDialog = false
                onChangePassword(oldPassword, newPassword)
            }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    val passwordMismatch = newPassword.isNotBlank() && repeatPassword.isNotBlank() && newPassword != repeatPassword

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменить пароль") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    label = { Text("Текущий пароль") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("Новый пароль") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = repeatPassword,
                    onValueChange = { repeatPassword = it },
                    label = { Text("Повторите пароль") },
                    supportingText = { if (passwordMismatch) Text("Пароли не совпадают") },
                    isError = passwordMismatch,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = oldPassword.isNotBlank() && newPassword.length >= 6 && newPassword == repeatPassword,
                onClick = { onSave(oldPassword, newPassword) }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutDialog(
    clients: List<ClientEntity>,
    packages: Map<String, List<WorkoutPackageEntity>>,
    initial: WorkoutEntity?,
    onDismiss: () -> Unit,
    onSave: (CreateWorkoutRequest) -> Unit = {},
    onSaveUpdate: (UpdateWorkoutRequest) -> Unit = {}
) {
    var type by remember { mutableStateOf(initial?.type ?: "strength") }
    var status by remember { mutableStateOf(initial?.status ?: "planned") }
    val initialDateTime = remember(initial) { initial?.dateTime?.toLocalDateTimeParts() ?: (LocalDate.now().toString() to "10:00") }
    var dateString by remember { mutableStateOf(initialDateTime.first) }
    var timeString by remember { mutableStateOf(initialDateTime.second) }
    var duration by remember { mutableStateOf((initial?.durationMin ?: 60).toString()) }
    var price by remember { mutableStateOf((initial?.price ?: 0.0).formatShort()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var clientSearch by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(initial?.clientIds?.toIdList().orEmpty().size > 1) }
    var selectedIds by remember { mutableStateOf(initial?.clientIds?.toIdList()?.toSet() ?: emptySet()) }
    var selectedPackageId by remember { mutableStateOf(initial?.packageId) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val filteredClients = clients.filter { "${it.lastName} ${it.firstName}".contains(clientSearch, ignoreCase = true) }
    val availablePackages = selectedIds.singleOrNull()?.let { clientId ->
        packages[clientId].orEmpty().filter { it.isActive && it.totalCount > it.usedCount }
    }.orEmpty()
    LaunchedEffect(selectedIds, group, availablePackages.map { it.id }) {
        if (group || selectedPackageId != null && availablePackages.none { it.id == selectedPackageId }) {
            selectedPackageId = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая тренировка" else "Редактировать тренировку") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SegmentedChoice(
                        first = "Индивидуальная",
                        second = "Групповая",
                        firstSelected = !group,
                        onFirst = { group = false; selectedIds = selectedIds.take(1).toSet() },
                        onSecond = { group = true }
                    )
                }
                item { ChipGroup("Вид", workoutTypes, type) { type = it } }
                item { ChipGroup("Статус", workoutStatuses, status) { status = it } }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text("Дата", style = MaterialTheme.typography.labelMedium)
                                Text(dateString, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text("Время", style = MaterialTheme.typography.labelMedium)
                                Text(timeString, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(duration, { duration = it }, label = { Text("Мин") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            price,
                            { price = it },
                            label = { Text("Цена") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = selectedPackageId == null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item { OutlinedTextField(notes, { notes = it }, label = { Text("Заметки") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(clientSearch, { clientSearch = it }, label = { Text("Поиск клиента") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                if (clients.isEmpty()) {
                    item { Text("Сначала добавьте клиента в разделе Клиенты.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(filteredClients, key = { it.id }) { client ->
                    val selected = selectedIds.contains(client.id)
                    val sessionsLeft = packages[client.id].orEmpty().sumOf { it.totalCount - it.usedCount }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedIds = if (group) {
                                if (selected) selectedIds - client.id else selectedIds + client.id
                            } else {
                                setOf(client.id)
                            }
                            selectedPackageId = null
                        },
                        label = { Text("${client.lastName} ${client.firstName} ($sessionsLeft)") }
                    )
                }
                if (availablePackages.isNotEmpty() && !group) {
                    item {
                        Text("Тренировка из блока", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item {
                        FilterChip(
                            selected = selectedPackageId == null,
                            onClick = { selectedPackageId = null },
                            label = { Text("Без блока") }
                        )
                    }
                    items(availablePackages, key = { it.id }) { pkg ->
                        val left = pkg.totalCount - pkg.usedCount
                        FilterChip(
                            selected = selectedPackageId == pkg.id,
                            onClick = {
                                selectedPackageId = pkg.id
                                price = (pkg.price / pkg.totalCount.coerceAtLeast(1)).formatShort()
                            },
                            label = { Text("Осталось $left тренировок из блока • ${(pkg.price / pkg.totalCount.coerceAtLeast(1)).formatMoney()} ₽ за тренировку") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = {
                    val durationValue = duration.toIntOrNull() ?: 60
                    val priceValue = price.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val dateTime = buildApiDateTime(dateString, timeString) ?: return@Button
                    if (initial == null) {
                        onSave(CreateWorkoutRequest(dateTime, durationValue, priceValue, type, status, selectedIds.toList(), notes, selectedPackageId))
                    } else {
                        onSaveUpdate(UpdateWorkoutRequest(dateTime, durationValue, priceValue, type, status, selectedIds.toList(), notes))
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateString.toPickerMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        dateString = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toString()
                    }
                    showDatePicker = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val parsedTime = runCatching { LocalTime.parse(timeString) }.getOrElse { LocalTime.of(10, 0) }
        val pickerState = rememberTimePickerState(
            initialHour = parsedTime.hour,
            initialMinute = parsedTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время тренировки") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(onClick = {
                    timeString = "%02d:%02d".format(pickerState.hour, pickerState.minute)
                    showTimePicker = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateJumpDialog(initial: LocalDate, onDismiss: () -> Unit, onSelect: (LocalDate) -> Unit) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial.toString().toPickerMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = {
                pickerState.selectedDateMillis?.let { millis ->
                    onSelect(
                        Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                    )
                }
            }) { Text("ОК") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    ) {
        DatePicker(state = pickerState, title = { Text("Переход к дате", modifier = Modifier.padding(24.dp)) })
    }
}

private data class ClientFormState(
    val firstName: String,
    val lastName: String,
    val phone: String,
    val height: Double,
    val weight: Double,
    val goal: String
)

@Composable
private fun ClientDialog(initial: ClientEntity?, onDismiss: () -> Unit, onSave: (ClientFormState) -> Unit) {
    var firstName by remember { mutableStateOf(initial?.firstName ?: "") }
    var lastName by remember { mutableStateOf(initial?.lastName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var height by remember { mutableStateOf((initial?.height ?: 0.0).formatShort()) }
    var weight by remember { mutableStateOf((initial?.weight ?: 0.0).formatShort()) }
    var goal by remember { mutableStateOf(initial?.goal ?: "") }
    val firstNameMissing = firstName.isBlank()
    val lastNameMissing = lastName.isBlank()
    val phoneValid = phone.isNotBlank() && phone.isLikelyPhone()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый клиент" else "Редактировать клиента") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    firstName,
                    { firstName = it },
                    label = { Text("Имя *") },
                    supportingText = { if (firstNameMissing) Text("Обязательное поле") },
                    isError = firstNameMissing,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    lastName,
                    { lastName = it },
                    label = { Text("Фамилия *") },
                    supportingText = { if (lastNameMissing) Text("Обязательное поле") },
                    isError = lastNameMissing,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    phone,
                    { phone = it },
                    label = { Text("Телефон") },
                    supportingText = { if (!phoneValid) Text("Введите номер в международном формате или российский номер") },
                    isError = !phoneValid,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(height, { height = it }, label = { Text("Рост") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(weight, { weight = it }, label = { Text("Вес") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(goal, { goal = it }, label = { Text("Цель") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = {
            Button(
                enabled = firstName.isNotBlank() && lastName.isNotBlank() && phoneValid,
                onClick = {
                    onSave(
                        ClientFormState(
                            firstName = firstName.trim(),
                            lastName = lastName.trim(),
                            phone = phone.trim(),
                            height = height.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            weight = weight.replace(",", ".").toDoubleOrNull() ?: 0.0,
                            goal = goal.trim()
                        )
                    )
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ClientDetailsDialog(
    client: ClientEntity,
    workouts: List<WorkoutEntity>,
    activePackages: List<WorkoutPackageEntity>,
    onDismiss: () -> Unit,
    onCreatePackage: (Int, Double) -> Unit,
    onSave: (UpdateClientRequest) -> Unit
) {
    val revenue = workouts.sumOf { it.price }
    var edit by remember { mutableStateOf(false) }
    var addPackage by remember { mutableStateOf(false) }

    if (edit) {
        ClientDialog(
            initial = client,
            onDismiss = { edit = false },
            onSave = {
                onSave(UpdateClientRequest(it.firstName, it.lastName, it.phone, it.height, it.weight, it.goal))
            }
        )
    } else if (addPackage) {
        PackageDialog(
            onDismiss = { addPackage = false },
            onSave = { totalCount, price ->
                addPackage = false
                onCreatePackage(totalCount, price)
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("${client.lastName} ${client.firstName}") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { InfoRow("Телефон", client.phone.ifBlank { "Телефон не указан" }) }
                    item { InfoRow("Цель", client.goal.ifBlank { "Не указана" }) }
                    item { InfoRow("Рост / вес", "${client.height.formatShort()} см / ${client.weight.formatShort()} кг") }
                    item { InfoRow("Тренировок", "${client.totalSessions}, осталось ${client.leftSessions}") }
                    item { InfoRow("Деньги", "${revenue.formatMoney()} ₽") }
                    item { SectionTitle("Активные блоки") }
                    if (activePackages.isEmpty()) {
                        item { Text("Активных блоков нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(activePackages, key = { it.id }) { pkg ->
                            PackageInfoCard(pkg)
                        }
                    }
                    item { SectionTitle("История тренировок") }
                    if (workouts.isEmpty()) {
                        item { Text("Пока нет тренировок", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(workouts.take(10), key = { it.id }) {
                            InfoRow(it.dateTime.take(10), "${it.type.toUiWorkoutType()} • ${it.price.formatMoney()} ₽")
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { addPackage = true }) { Text("Блок") }
                    Button(onClick = { edit = true }) { Text("Редактировать") }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
        )
    }
}

@Composable
private fun PackageInfoCard(pkg: WorkoutPackageEntity) {
    val left = (pkg.totalCount - pkg.usedCount).coerceAtLeast(0)
    val oneWorkoutPrice = pkg.price / pkg.totalCount.coerceAtLeast(1)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Блок на ${pkg.totalCount} тренировок", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                AssistChip(onClick = {}, label = { Text(if (pkg.isActive) "Активен" else "Закрыт") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("Использовано: ${pkg.usedCount}") })
                AssistChip(onClick = {}, label = { Text("Осталось: $left") })
            }
            InfoRow("Стоимость блока", "${pkg.price.formatMoney()} ₽")
            InfoRow("Цена тренировки", "${oneWorkoutPrice.formatMoney()} ₽")
        }
    }
}

@Composable
private fun PackageDialog(onDismiss: () -> Unit, onSave: (Int, Double) -> Unit) {
    var totalCount by remember { mutableStateOf("8") }
    var price by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый блок тренировок") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    totalCount,
                    { totalCount = it },
                    label = { Text("Количество тренировок") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    price,
                    { price = it },
                    label = { Text("Стоимость блока") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = (totalCount.toIntOrNull() ?: 0) > 0,
                onClick = {
                    onSave(
                        totalCount.toIntOrNull() ?: 0,
                        price.replace(",", ".").toDoubleOrNull() ?: 0.0
                    )
                }
            ) { Text("Создать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DateStrip(selectedDate: LocalDate, onDateChange: (LocalDate) -> Unit) {
    val dates = (-3..10).map { LocalDate.now().plusDays(it.toLong()) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(dates) { date ->
            val selected = date == selectedDate
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 76.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onDateChange(date) },
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(date.dayOfWeek.toShortRu(), style = MaterialTheme.typography.labelLarge)
                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun SegmentedChoice(
    first: String,
    second: String,
    firstSelected: Boolean,
    onFirst: () -> Unit,
    onSecond: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentButton(first, firstSelected, onFirst, Modifier.weight(1f))
        SegmentButton(second, !firstSelected, onSecond, Modifier.weight(1f))
    }
}

@Composable
private fun SegmentButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChipGroup(title: String, values: List<String>, selected: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(values) { value ->
                FilterChip(selected = selected == value, onClick = { onSelected(value) }, label = { Text(value.toUiLabel()) })
            }
        }
    }
}

@Composable
private fun LoadingOverlay(loading: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        if (loading) {
            Surface(
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Text(
            "Нет соединения. Изменения сохраняются локально и синхронизируются позже.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ErrorNotice(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun SuccessNotice(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoRow(title: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TimePill(text: String) {
    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(8.dp)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Avatar(text: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
    }
}

private fun Context.hasNetwork(): Boolean {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun Modifier.pullDownToRefresh(enabled: Boolean, onRefresh: () -> Unit): Modifier {
    if (!enabled) return this
    return pointerInput(Unit) {
        var dragDistance = 0f
        detectVerticalDragGestures(
            onDragStart = { dragDistance = 0f },
            onVerticalDrag = { _, dragAmount ->
                if (dragAmount > 0f) {
                    dragDistance += dragAmount
                    if (dragDistance > 140f) {
                        dragDistance = -1000f
                        onRefresh()
                    }
                }
            },
            onDragEnd = { dragDistance = 0f },
            onDragCancel = { dragDistance = 0f }
        )
    }
}

private fun LocalDate.toPeriodStart(): String =
    atStartOfDay().atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

private fun LocalDate.toPeriodEnd(): String =
    plusMonths(1).minusDays(1).atTime(23, 59, 59).atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

private fun java.time.DayOfWeek.toShortRu(): String = when (this) {
    java.time.DayOfWeek.MONDAY -> "Пн"
    java.time.DayOfWeek.TUESDAY -> "Вт"
    java.time.DayOfWeek.WEDNESDAY -> "Ср"
    java.time.DayOfWeek.THURSDAY -> "Чт"
    java.time.DayOfWeek.FRIDAY -> "Пт"
    java.time.DayOfWeek.SATURDAY -> "Сб"
    java.time.DayOfWeek.SUNDAY -> "Вс"
}

private fun String.toIdList(): List<String> = split(",").map { it.trim() }.filter { it.isNotEmpty() }

private fun String.toDisplayTime(): String =
    toLocalDateTimeParts().second

private fun String.toDisplayDate(): String {
    return try {
        val ld = LocalDate.parse(this)
        ld.format(DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale("ru")))
    } catch (e: Exception) {
        this
    }
}

private fun Throwable?.toNullableUiMessage(): String? = this?.toUiMessage("Не удалось выполнить действие.")

private fun Throwable?.toUiMessage(fallback: String): String {
    val original = this?.message.orEmpty()
    val raw = original.lowercase()
    return when {
        this == null -> fallback
        "failed to connect" in raw || "unable to resolve host" in raw || "timeout" in raw || "permission denied" in raw ->
            "Нет подключения к серверу. Данные останутся на устройстве и синхронизируются позже."
        "401" in raw || "unauthorized" in raw ->
            "Сессия истекла. Войдите в аккаунт заново."
        "403" in raw || "forbidden" in raw ->
            "Нет доступа к этим данным."
        "404" in raw || "not found" in raw ->
            "Запись не найдена. Обновите данные, возможно она была удалена."
        "409" in raw || "conflict" in raw ->
            "Такая запись уже существует или была изменена на другом устройстве."
        "422" in raw || "validation" in raw ->
            "Проверьте заполнение полей."
        "500" in raw || "502" in raw || "503" in raw || "504" in raw ->
            "Сервер временно недоступен. Попробуйте позже."
        original.isNotBlank() && !raw.contains("exception") -> original
        else -> fallback
    }
}

private fun Int.toAuthMessage(): String = when (this) {
    400 -> "Проверьте корректность email и пароля."
    401 -> "Неверный email или пароль."
    403 -> "Email еще не подтвержден."
    404 -> "Аккаунт с таким email не найден."
    409 -> "Пользователь с таким email уже существует."
    in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
    else -> "Не удалось выполнить действие. Попробуйте еще раз."
}

private fun Int.toVerifyEmailMessage(): String = when (this) {
    400 -> "Проверьте email и код подтверждения."
    401, 403 -> "Код подтверждения неверный или истек."
    404 -> "Аккаунт с таким email не найден."
    in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
    else -> "Не удалось подтвердить email. Попробуйте еще раз."
}

private fun Int.toChangePasswordMessage(): String = when (this) {
    400 -> "Проверьте новый пароль."
    401, 403 -> "Текущий пароль указан неверно."
    in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
    else -> "Не удалось изменить пароль. Попробуйте еще раз."
}

private fun buildApiDateTime(dateText: String, timeText: String): String? {
    return try {
        val localDate = LocalDate.parse(dateText.trim())
        val localTime = LocalTime.parse(timeText.trim())
        ZonedDateTime.of(localDate, localTime, ZoneId.systemDefault())
            .withZoneSameInstant(ZoneOffset.UTC)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    } catch (e: Exception) {
        null
    }
}

private fun String.toLocalDateTimeParts(): Pair<String, String> {
    return try {
        val localDateTime = ZonedDateTime.parse(this).withZoneSameInstant(ZoneId.systemDefault())
        localDateTime.toLocalDate().toString() to localDateTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
    } catch (e: Exception) {
        val fallbackDate = take(10).ifBlank { LocalDate.now().toString() }
        val fallbackTime = substringAfter("T", "10:00").take(5).ifBlank { "10:00" }
        fallbackDate to fallbackTime
    }
}

private fun String.toLocalDateKey(): String = toLocalDateTimeParts().first

private fun String.toLocalSortKey(): String = "${toLocalDateTimeParts().first}T${toLocalDateTimeParts().second}"

private fun String.toPickerMillis(): Long? {
    return runCatching {
        LocalDate.parse(this)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()
}

private fun String.toUiWorkoutType(): String = when (this) {
    "strength" -> "Силовая"
    "cardio" -> "Кардио"
    "stretch" -> "Растяжка"
    "functional" -> "Функциональная"
    else -> this
}

private fun String.toUiStatus(): String = when (this) {
    "planned" -> "Запланирована"
    "completed" -> "Завершена"
    "cancelled" -> "Отменена"
    else -> this
}

private fun String.toUiLabel(): String {
    val type = toUiWorkoutType()
    return if (type == this) toUiStatus() else type
}

private fun String.isLikelyPhone(): Boolean {
    val compact = filter { it.isDigit() || it == '+' }
    return compact.length in 10..16 && (compact.startsWith("+") || compact.startsWith("7") || compact.startsWith("8"))
}

private fun Double.formatMoney(): String =
    if (this % 1.0 == 0.0) toInt().toString() else String.format(Locale.US, "%.2f", this)

private fun Double.formatShort(): String =
    if (this % 1.0 == 0.0) toInt().toString() else String.format(Locale.US, "%.1f", this)
