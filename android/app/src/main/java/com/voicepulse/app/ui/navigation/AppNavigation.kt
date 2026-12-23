package com.voicepulse.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.voicepulse.app.ui.screens.AuthScreen
import com.voicepulse.app.ui.screens.DirectMessageThreadScreen
import com.voicepulse.app.ui.screens.DirectMessagesInboxScreen
import com.voicepulse.app.ui.screens.ModerationScreen
import com.voicepulse.app.ui.screens.ProfileScreen
import com.voicepulse.app.ui.screens.RoomsHomeScreen
import com.voicepulse.app.ui.screens.VoiceChatRoomScreen
import com.voicepulse.app.ui.screens.WalletGiftsScreen
import com.voicepulse.app.ui.state.AppViewModel
import com.voicepulse.app.ui.theme.SurfaceCard

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab("rooms", "الغرف", Icons.Rounded.Forum),
    BottomTab("dms", "الخاص", Icons.Rounded.ChatBubble),
    BottomTab("wallet", "المحفظة", Icons.Rounded.AccountBalanceWallet),
    BottomTab("profile", "حسابي", Icons.Rounded.Person)
)

@Composable
fun VoicePulseRoot(viewModel: AppViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    if (currentUser == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
                AuthScreen(
                    isFirebaseBacked = viewModel.isFirebaseBacked,
                    onSignInEmail = viewModel::signInEmail,
                    onRegisterEmail = viewModel::registerEmail,
                    onSignInDemo = viewModel::signInDemo
                )
            }
        }
        return
    }

    val user = currentUser!!
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    val rooms by viewModel.rooms.collectAsState()
    val directoryUsers by viewModel.directoryUsers.collectAsState()
    val dmThreads by viewModel.dmThreads.collectAsState()
    val gifts by viewModel.gifts.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isMicMuted by viewModel.isMicMuted.collectAsState()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = SurfaceCard) {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo("rooms") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "rooms",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("rooms") {
                RoomsHomeScreen(
                    rooms = rooms,
                    userCoins = user.coins,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    onCategorySelected = viewModel::setCategory,
                    onSearchChanged = viewModel::setSearch,
                    onOpenRoom = { roomId ->
                        viewModel.joinRoom(roomId) {
                            navController.navigate("room/$roomId")
                        }
                    },
                    onCreateRoom = { title, cat, desc ->
                        viewModel.createRoom(title, cat, desc) { newRoomId ->
                            navController.navigate("room/$newRoomId")
                        }
                    }
                )
            }

            composable(
                route = "room/{roomId}",
                arguments = listOf(navArgument("roomId") { type = NavType.StringType })
            ) { entry ->
                val roomId = entry.arguments?.getString("roomId") ?: return@composable
                val room = rooms.find { it.id == roomId } ?: return@composable
                VoiceChatRoomScreen(
                    room = room,
                    currentUserId = user.uid,
                    userCoins = user.coins,
                    gifts = gifts,
                    isMicMuted = isMicMuted,
                    onBack = {
                        viewModel.leaveRoom(roomId)
                        navController.popBackStack()
                    },
                    onSeatClicked = { seatIdx -> viewModel.onSeatClicked(roomId, seatIdx) },
                    onToggleMicMute = { viewModel.toggleMicMute(roomId) },
                    onSendMessage = { text -> viewModel.sendRoomMessage(roomId, text) },
                    onSendGift = { receiverId, giftId -> viewModel.sendGift(roomId, receiverId, giftId) },
                    onOpenModeration = { navController.navigate("moderation/$roomId") }
                )
            }

            composable(
                route = "moderation/{roomId}",
                arguments = listOf(navArgument("roomId") { type = NavType.StringType })
            ) { entry ->
                val roomId = entry.arguments?.getString("roomId") ?: return@composable
                val room = rooms.find { it.id == roomId } ?: return@composable
                ModerationScreen(
                    room = room,
                    currentUserId = user.uid,
                    onBack = { navController.popBackStack() },
                    onAction = { targetUid, action -> viewModel.applyModeration(roomId, targetUid, action) },
                    onToggleSeatLock = { seatIdx, locked -> viewModel.toggleSeatLock(roomId, seatIdx, locked) }
                )
            }

            composable("dms") {
                DirectMessagesInboxScreen(
                    threads = dmThreads,
                    directoryUsers = directoryUsers,
                    onOpenThread = { threadId -> navController.navigate("dm/$threadId") },
                    onStartChatWithUser = { peerUid ->
                        viewModel.openDm(peerUid) { threadId ->
                            navController.navigate("dm/$threadId")
                        }
                    }
                )
            }

            composable(
                route = "dm/{threadId}",
                arguments = listOf(navArgument("threadId") { type = NavType.StringType })
            ) { entry ->
                val threadId = entry.arguments?.getString("threadId") ?: return@composable
                val thread = dmThreads.find { it.id == threadId } ?: return@composable
                DirectMessageThreadScreen(
                    thread = thread,
                    currentUserId = user.uid,
                    onBack = { navController.popBackStack() },
                    onSend = { text -> viewModel.sendDm(threadId, text) }
                )
            }

            composable("wallet") {
                WalletGiftsScreen(
                    coins = user.coins,
                    gifts = gifts,
                    transactions = transactions,
                    isFirebaseBacked = viewModel.isFirebaseBacked,
                    onClaimDailyBonus = viewModel::claimDailyBonus,
                    onAddDemoCoins = viewModel::addDemoCoins
                )
            }

            composable("profile") {
                ProfileScreen(
                    user = user,
                    directoryUsers = directoryUsers,
                    onUpdateProfile = viewModel::updateProfile,
                    onToggleFriend = viewModel::toggleFriend,
                    onSignOut = viewModel::signOut
                )
            }
        }
    }
}
