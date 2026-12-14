package com.kampus.pau.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kampus.pau.ui.AppViewModel
import com.kampus.pau.ui.Tab
import kotlinx.coroutines.delay

private data class NavItem(val tab: Tab, val label: String, val icon: ImageVector)

private val NAV = listOf(
    NavItem(Tab.Today, "Bugün", KIcons.Today),
    NavItem(Tab.Schedule, "Program", KIcons.Today2),
    NavItem(Tab.Grades, "Notlar", KIcons.School),
    NavItem(Tab.Food, "Yemek", KIcons.Restaurant),
    NavItem(Tab.More, "Daha", Icons.Filled.Person),
)

@Composable
fun MainScreen(vm: AppViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val webUrl by vm.webUrl.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }

    // Uygulama öndeyken Mobil Onay'ı 5 sn'de bir yokla (resmi site de böyle yapıyor).
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.refreshApproval()
            while (true) {
                delay(5_000)
                vm.refreshApproval()
            }
        }
    }

    LaunchedEffect(data.toast) {
        data.toast?.let { snack.showSnackbar(it); vm.consumeToast() }
    }

    webUrl?.let { url ->
        WebScreen(vm, url, onClose = vm::closeWeb)
        return
    }

    BackHandler(enabled = tab != Tab.Today) { vm.openTab(Tab.Today) }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
            Hairline()
            NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                NAV.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item.tab || (tab == Tab.News && item.tab == Tab.Today),
                        onClick = { vm.openTab(item.tab) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            // Anlık geçiş: çapraz solma iki ekranı üst üste bindiriyordu.
            when (tab) {
                    Tab.Today -> TodayScreen(vm, data)
                    Tab.Schedule -> ScheduleScreen(vm, data)
                    Tab.Grades -> GradesScreen(vm, data)
                    Tab.Food -> FoodScreen(vm, data)
                    Tab.News -> NewsScreen(vm, data)
                    Tab.More -> MoreScreen(vm, data)
            }
        }
    }
}
