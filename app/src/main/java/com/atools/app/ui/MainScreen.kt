package com.atools.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atools.app.R
import com.atools.app.ui.charge.ChargeFeature
import com.atools.app.ui.charge.ChargeViewModel
import com.atools.app.ui.countdown.CountdownScreen
import com.atools.app.ui.thought.ThoughtFeature
import com.atools.app.ui.thought.ThoughtViewModel

private data class TabItem(
    val titleRes: Int,
    val iconRes: Int,
)

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val tabs = listOf(
        TabItem(R.string.tab_countdown, R.drawable.ic_tab_countdown),
        TabItem(R.string.tab_charge, R.drawable.ic_tab_charge),
        TabItem(R.string.tab_thought, R.drawable.ic_tab_thought),
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = context.getString(tab.titleRes),
                            )
                        },
                        label = { Text(context.getString(tab.titleRes)) },
                    )
                }
            }
        },
    ) { padding ->
        when (selectedTab) {
            0 -> CountdownScreen(modifier = Modifier.padding(padding))
            1 -> ChargeFeature(modifier = Modifier.padding(padding), viewModel = viewModel())
            else -> ThoughtFeature(modifier = Modifier.padding(padding), viewModel = viewModel())
        }
    }
}
