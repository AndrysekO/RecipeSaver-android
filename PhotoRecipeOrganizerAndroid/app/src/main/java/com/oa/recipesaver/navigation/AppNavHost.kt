package com.oa.recipesaver.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.feature.common.adaptiveContentWidth
import com.oa.recipesaver.feature.recipedetail.RecipeDetailScreen
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.feature.recipeform.AddNewRecipeViewModel
import com.oa.recipesaver.feature.recipeform.EditRecipeViewModel
import com.oa.recipesaver.feature.recipeform.RecipeFormScreen
import com.oa.recipesaver.feature.recipeform.RecipeFormViewModel
import com.oa.recipesaver.feature.recipelist.RecipeListScreen
import com.oa.recipesaver.feature.settings.SettingsScreen
import com.oa.recipesaver.feature.shoppinglist.ShoppingListScreen
import com.oa.recipesaver.feature.shoppingtextrecognition.ShoppingTextRecognitionScreen
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

private data class BottomBarTab(
    val route: Route,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
)

/**
 * The three tab roots, in iOS's order.
 *
 * Composable because the recipes icon is a drawable — the pot logo converted from the iOS
 * `logoPotWhite` asset — and resolving it to an [ImageVector] needs composition. The other two
 * are the Material equivalents named in `01-product-spec.md`.
 */
@Composable
private fun bottomBarTabs(): List<BottomBarTab> = listOf(
    BottomBarTab(
        route = Route.RecipeList,
        labelRes = R.string.tab_title_recipes,
        icon = ImageVector.vectorResource(R.drawable.ic_tab_recipes),
    ),
    BottomBarTab(
        route = Route.ShoppingList,
        labelRes = R.string.tab_title_shopping_list,
        icon = Icons.Outlined.ShoppingCart,
    ),
    BottomBarTab(
        route = Route.Settings,
        labelRes = R.string.tab_title_settings,
        icon = Icons.Outlined.Settings,
    ),
)

@Composable
fun AppNavHost() {
    val navController = rememberNavController()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val tabs = bottomBarTabs()

    // The bar belongs to the three tab roots only — iOS hides its tab bar on any pushed screen
    // (`.toolbar(path.isEmpty ? .visible : .hidden)`). It also buys back the ~80dp the OCR
    // screen's fixed 480dp selection area needs to fit comfortably.
    val showBottomBar = tabs.any { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    Scaffold(
        bottomBar = {
            if (!showBottomBar) return@Scaffold

            // iOS tints the tab bar with the brand orange and shows no selection pill, so the
            // Material defaults (purple indicator over surfaceContainer) are overridden here.
            NavigationBar(containerColor = AppColors.Background) {
                tabs.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.hasRoute(tab.route::class)
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(imageVector = tab.icon, contentDescription = null) },
                        // Null contentDescription on the icon: the label already names the tab,
                        // so announcing both would just repeat it.
                        label = { Text(text = stringResource(tab.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AppColors.Primary,
                            selectedTextColor = AppColors.Primary,
                            unselectedIconColor = AppColors.DarkGray,
                            unselectedTextColor = AppColors.DarkGray,
                            indicatorColor = Color.Transparent,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.RecipeList,
            // Applied here rather than per screen: every destination is content that should be
            // capped on a tablet, and iOS likewise attaches `adaptiveContentWidth()` to each tab
            // root and every pushed destination.
            modifier = Modifier
                .padding(innerPadding)
                .adaptiveContentWidth(),
        ) {
            composable<Route.RecipeList> {
                RecipeListScreen(
                    onNavigateToRecipeForm = { photoSource ->
                        navController.navigate(Route.RecipeForm(photoSource = photoSource))
                    },
                    onNavigateToRecipeDetail = { recipeId ->
                        navController.navigate(Route.RecipeDetail(recipeId))
                    },
                )
            }
            composable<Route.RecipeForm> { backStackEntry ->
                // Read straight off this NavBackStackEntry's own SavedStateHandle — the same
                // instance ShoppingTextRecognitionScreen's Accept writes into via
                // previousBackStackEntry. Routing this through a Hilt-injected ViewModel
                // SavedStateHandle instead silently breaks it: that handle is a *different*
                // instance from the NavBackStackEntry's, so the result never arrives.
                val recognizedIngredientsJson by backStackEntry.savedStateHandle
                    .getStateFlow<String?>(RECOGNIZED_INGREDIENTS_RESULT_KEY, null)
                    .collectAsState()
                val recognizedIngredients = remember(recognizedIngredientsJson) {
                    recognizedIngredientsJson?.let { resultJson.decodeFromString<List<RecognizedTextItem>>(it) }
                }

                // The form's mode is fixed for the life of this back stack entry, so choosing
                // the ViewModel type from the route argument is stable across recompositions.
                val recipeId = backStackEntry.toRoute<Route.RecipeForm>().recipeId
                val formViewModel: RecipeFormViewModel = if (recipeId == null) {
                    hiltViewModel<AddNewRecipeViewModel>()
                } else {
                    hiltViewModel<EditRecipeViewModel>()
                }

                RecipeFormScreen(
                    viewModel = formViewModel,
                    onBackClick = { navController.popBackStack() },
                    // ADD pops to the list root, EDIT pops once back to the detail screen (§B11).
                    onSubmitSuccess = {
                        if (recipeId == null) {
                            navController.popBackStack(Route.RecipeList, inclusive = false)
                        } else {
                            navController.popBackStack()
                        }
                    },
                    onNavigateToScan = { uris ->
                        navController.navigate(
                            Route.ShoppingTextRecognition(photoUris = uris.map { it.toString() }),
                        )
                    },
                    recognizedIngredients = recognizedIngredients,
                    onRecognizedIngredientsConsumed = {
                        backStackEntry.savedStateHandle[RECOGNIZED_INGREDIENTS_RESULT_KEY] = null
                    },
                )
            }
            composable<Route.RecipeDetail> { backStackEntry ->
                val recipeId = backStackEntry.toRoute<Route.RecipeDetail>().recipeId

                // Same result channel the recipe form uses; what differs is what the caller does
                // with the items — detail writes them straight to the DB and adds the recipe to
                // the cart, the form only holds them until it is submitted (§05).
                val recognizedIngredientsJson by backStackEntry.savedStateHandle
                    .getStateFlow<String?>(RECOGNIZED_INGREDIENTS_RESULT_KEY, null)
                    .collectAsState()
                val recognizedIngredients = remember(recognizedIngredientsJson) {
                    recognizedIngredientsJson?.let { resultJson.decodeFromString<List<RecognizedTextItem>>(it) }
                }

                RecipeDetailScreen(
                    onBackClick = { navController.popBackStack() },
                    onNavigateToEdit = {
                        navController.navigate(Route.RecipeForm(recipeId = recipeId))
                    },
                    onNavigateToScan = { uris ->
                        navController.navigate(
                            Route.ShoppingTextRecognition(photoUris = uris.map { it.toString() }),
                        )
                    },
                    recognizedIngredients = recognizedIngredients,
                    onRecognizedIngredientsConsumed = {
                        backStackEntry.savedStateHandle[RECOGNIZED_INGREDIENTS_RESULT_KEY] = null
                    },
                )
            }
            composable<Route.ShoppingTextRecognition> {
                ShoppingTextRecognitionScreen(
                    onBackClick = { navController.popBackStack() },
                    onAccept = { items ->
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(RECOGNIZED_INGREDIENTS_RESULT_KEY, resultJson.encodeToString(items))
                        navController.popBackStack()
                    },
                )
            }
            composable<Route.ShoppingList> { ShoppingListScreen() }
            composable<Route.Settings> { SettingsScreen() }
        }
    }
}
