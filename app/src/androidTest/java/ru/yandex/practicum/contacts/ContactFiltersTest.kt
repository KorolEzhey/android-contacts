package ru.yandex.practicum.contacts

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.PermissionStatus
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.yandex.practicum.contacts.data.models.Contact
import ru.yandex.practicum.contacts.data.models.CountryCode
import ru.yandex.practicum.contacts.data.models.MessagingApp
import ru.yandex.practicum.contacts.data.models.SortOrder
import ru.yandex.practicum.contacts.domain.repository.ContactsRepository
import ru.yandex.practicum.contacts.domain.usecase.GetContactsUseCase
import ru.yandex.practicum.contacts.presentation.main.ContactsScreen
import ru.yandex.practicum.contacts.presentation.main.ContactsViewModel

@OptIn(ExperimentalPermissionsApi::class)
@RunWith(AndroidJUnit4::class)
class ContactFiltersTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun filtersPersistAndCombineWithSorting() {
        val countries = CountryCode.COMMON_CODES
        val telegram = MessagingApp.TELEGRAM
        val whatsapp = MessagingApp.WHATS_APP
        val repository = object : ContactsRepository {
            override fun getContacts() = flowOf(
                listOf(
                    Contact(1, "Alice", "Zimmer", "+15550101", listOf(telegram)),
                    Contact(2, "Bob", "Adams", "+445550102", listOf(whatsapp)),
                    Contact(3, "Cara", "Brown", "+495550103", listOf(telegram)),
                    Contact(4, "Dana", "Cole", "+15550104", listOf(MessagingApp.VIBER))
                )
            )
        }
        val model = ContactsViewModel(GetContactsUseCase(repository))
        val permission = object : PermissionState {
            override val permission = android.Manifest.permission.READ_CONTACTS
            override val status = PermissionStatus.Granted
            override fun launchPermissionRequest() = Unit
        }
        compose.setContent {
            MaterialTheme {
                ContactsScreen(permissionState = permission, viewModel = model)
            }
        }
        val countryMenu = compose.activity.getString(R.string.menu_country)
        val messengerMenu = compose.activity.getString(R.string.menu_filter)
        val sortingMenu = compose.activity.getString(R.string.menu_sort)
        val close = compose.activity.getString(R.string.close)

        fun chooseCountry(index: Int) {
            compose.onNodeWithContentDescription(countryMenu).performClick()
            compose.onNodeWithText(countries[index].country).performClick()
        }
        fun chooseMessenger(app: MessagingApp) {
            compose.onNodeWithContentDescription(messengerMenu).performClick()
            compose.onNodeWithText(app.name).performClick()
        }

        chooseCountry(0)
        chooseCountry(1)
        compose.runOnIdle { assertEquals(setOf(countries[0], countries[1]), model.selectedCountryCodes) }
        chooseCountry(0)
        chooseCountry(0)
        compose.onNodeWithContentDescription(countryMenu).performClick()
        compose.onNodeWithText(countries[0].country).assertIsDisplayed()
        compose.onAllNodes(isToggleable())[0].assertIsOn()
        compose.onAllNodes(isToggleable())[1].assertIsOn()
        val countryTitle = compose.activity.getString(R.string.filter_by_country_code)
        compose.onNodeWithText(countryTitle).performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 650f, durationMillis = 500)
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(countries[0].country).fetchSemanticsNodes().isEmpty()
        }
        compose.runOnIdle { assertEquals(setOf(countries[0], countries[1]), model.selectedCountryCodes) }

        chooseMessenger(telegram)
        chooseMessenger(whatsapp)
        compose.runOnIdle {
            assertEquals(setOf(telegram, whatsapp), model.selectedMessagingApps)
            assertEquals(listOf("Alice", "Bob"), model.getFilteredAndSortedContacts().map { it.firstName })
        }
        compose.onNodeWithContentDescription(messengerMenu).performClick()
        compose.onNodeWithText(telegram.name).assertIsDisplayed()
        compose.onAllNodes(isToggleable())[0].assertIsOn()
        compose.onAllNodes(isToggleable())[1].assertIsOn()
        compose.onNodeWithContentDescription(close).performClick()

        compose.onNodeWithContentDescription(sortingMenu).performClick()
        compose.onNodeWithText(SortOrder.LAST_NAME_ASC.displayName).assertIsDisplayed()
        compose.onAllNodes(isToggleable())[SortOrder.LAST_NAME_ASC.ordinal].performClick()
        compose.runOnIdle {
            assertEquals(SortOrder.LAST_NAME_ASC, model.sortOrder)
            assertEquals(setOf(countries[0], countries[1]), model.selectedCountryCodes)
            assertEquals(setOf(telegram, whatsapp), model.selectedMessagingApps)
            assertEquals(listOf("Bob", "Alice"), model.getFilteredAndSortedContacts().map { it.firstName })
        }
        compose.onNodeWithText("Bob Adams").assertIsDisplayed()
        compose.onNodeWithText("Alice Zimmer").assertIsDisplayed()
    }
}
