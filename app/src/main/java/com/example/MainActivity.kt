package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.BakirKhataDatabase
import com.example.data.model.CustomerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.ui.LedgerViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AddEditCustomerDialog
import com.example.ui.components.AddTransactionDialog
import com.example.ui.components.BackupRestoreDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ConfirmRestoreDialog
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.BakirKhataTheme
import com.example.util.BanglaFormatters
import com.example.util.IntentHelpers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = BakirKhataDatabase.getInstance(applicationContext)
        val repository = LedgerRepository(database.ledgerDao(), applicationContext)

        setContent {
            BakirKhataTheme {
                val ledgerViewModel: LedgerViewModel = viewModel(
                    factory = LedgerViewModel.provideFactory(repository)
                )
                BakirKhataApp(viewModel = ledgerViewModel)
            }
        }
    }
}

@Composable
fun BakirKhataApp(viewModel: LedgerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val selectedDetail by viewModel.selectedCustomerDetail.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var addingTransactionType by remember { mutableStateOf<TransactionType?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context.contentResolver, uri)
            showBackupDialog = false
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            showBackupDialog = false
            viewModel.loadBackupForPreview(context.contentResolver, uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(context.getString(event.messageResId))
                }
            }
        }
    }

    AnimatedContent(
        targetState = selectedDetail,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
        },
        label = "screen_transition"
    ) { detail ->
        if (detail == null) {
            HomeScreen(
                uiState = homeState,
                snackbarHostState = snackbarHostState,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onCustomerClick = { customerId -> viewModel.selectCustomer(customerId) },
                onAddCustomerClick = { showAddCustomerDialog = true },
                onBackupClick = { showBackupDialog = true }
            )
        } else {
            CustomerDetailScreen(
                detail = detail,
                snackbarHostState = snackbarHostState,
                onBack = { viewModel.selectCustomer(null) },
                onCallClick = { phone ->
                    val opened = IntentHelpers.openPhoneDialer(context, phone)
                    if (!opened) {
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.dialer_error))
                        }
                    }
                },
                onEditCustomerClick = { editingCustomer = detail.customer },
                onDeleteCustomerClick = { deletingCustomer = detail.customer },
                onGiveCreditClick = { addingTransactionType = TransactionType.CREDIT },
                onTakePaymentClick = { addingTransactionType = TransactionType.PAYMENT },
                onWhatsAppReminderClick = {
                    val opened = IntentHelpers.openWhatsAppReminder(
                        context = context,
                        customerName = detail.customer.name,
                        phone = detail.customer.phone,
                        dueAmount = detail.currentDue
                    )
                    if (!opened) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.whatsapp_not_installed_error)
                            )
                        }
                    }
                },
                onDeleteTransactionClick = { tx -> deletingTransaction = tx }
            )
        }
    }

    if (showAddCustomerDialog) {
        AddEditCustomerDialog(
            onDismiss = { showAddCustomerDialog = false },
            onSave = { name, phone ->
                viewModel.addCustomer(name = name, phone = phone, openAfterSave = false)
                showAddCustomerDialog = false
            }
        )
    }

    editingCustomer?.let { customer ->
        AddEditCustomerDialog(
            existingCustomer = customer,
            onDismiss = { editingCustomer = null },
            onSave = { name, phone ->
                viewModel.updateCustomer(customer = customer, name = name, phone = phone)
                editingCustomer = null
            }
        )
    }

    val currentCustomer = selectedDetail?.customer
    addingTransactionType?.let { type ->
        if (currentCustomer != null) {
            AddTransactionDialog(
                initialType = type,
                onDismiss = { addingTransactionType = null },
                onSave = { chosenType, amount, timestamp, note ->
                    viewModel.addTransaction(
                        customerId = currentCustomer.id,
                        type = chosenType,
                        amount = amount,
                        timestamp = timestamp,
                        note = note
                    )
                    addingTransactionType = null
                }
            )
        }
    }

    if (showBackupDialog) {
        BackupRestoreDialog(
            isBusy = isBusy,
            onExportClick = {
                createBackupLauncher.launch(BanglaFormatters.buildDefaultBackupFileName())
            },
            onRestoreClick = {
                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showBackupDialog = false }
        )
    }

    pendingRestore?.let { preview ->
        ConfirmRestoreDialog(
            pendingRestore = preview,
            onConfirm = { viewModel.confirmRestore() },
            onDismiss = { viewModel.dismissPendingRestore() }
        )
    }

    deletingCustomer?.let { customer ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_customer_title),
            message = stringResource(R.string.confirm_delete_customer_message, customer.name),
            onConfirm = {
                viewModel.deleteCustomer(customer.id)
                deletingCustomer = null
            },
            onDismiss = { deletingCustomer = null }
        )
    }

    deletingTransaction?.let { tx ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_transaction_title),
            message = stringResource(
                R.string.confirm_delete_transaction_message,
                BanglaFormatters.formatBanglaTaka(tx.amount)
            ),
            onConfirm = {
                viewModel.deleteTransaction(tx.id)
                deletingTransaction = null
            },
            onDismiss = { deletingTransaction = null }
        )
    }
}
