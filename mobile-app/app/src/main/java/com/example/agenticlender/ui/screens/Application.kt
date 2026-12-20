package com.example.agenticlender.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.firebase.Timestamp
import com.google.firebase.storage.FirebaseStorage
import androidx.compose.runtime.rememberCoroutineScope
import com.example.agenticlender.data.ApplicationRepository
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agenticlender.ui.viewmodel.ApplicationViewModel
import com.google.firebase.auth.FirebaseAuth

enum class StepStatus(val label: String, val color: Color) {
    COMPLETED("Completed", Color(0xFF43A047)),
    IN_PROGRESS("In Progress", Color(0xFF1E88E5)),
    NOT_STARTED("Not Started", Color(0xFF757575))
}

// Main Application
@Composable
fun ApplicationScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateToPersonalDetails: () -> Unit = {},
    onNavigateToEmployment: () -> Unit = {},
    onNavigateToDebtsAndCommitments: () -> Unit = {},
    onNavigateToDepositAndAssets: () -> Unit = {},
    onNavigateToLoanRequest: () -> Unit = {},
    onNavigateToPropertyDetails: () -> Unit = {},
    onNavigateToUpload: () -> Unit = {},
    onNavigateToConsent: () -> Unit = {},
    onNavigateToReview: () -> Unit = {},
    onNavigateToSelectApplicationType: () -> Unit = {}
) {
    val currentUser = FirebaseAuth.getInstance().currentUser
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val applicationType = appData.applicationType.ifBlank { "Mortgage" }

    val step1Status = uiState.step1Status
    val step2Status = uiState.step2Status
    val step3Status = uiState.step3Status
    val step4Status = uiState.step4Status
    val step5Status = uiState.step5Status
    val step6Status = uiState.step6Status
    val step7Status = uiState.step7Status
    val step8Status = uiState.step8Status

    val steps = listOf(
        step1Status, step2Status, step3Status, step4Status,
        step5Status, step6Status, step7Status, step8Status
    )
    val completedCount = steps.count { it == StepStatus.COMPLETED }
    val progressVal = completedCount.toFloat() / steps.size
    val progressPercent = (progressVal * 100).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Application Hub",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$applicationType Application • REF-${currentUser?.uid?.take(6)?.uppercase() ?: "DRAFT"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (step8Status != StepStatus.COMPLETED) {
                OutlinedButton(onClick = onNavigateToSelectApplicationType) {
                    Text("Change Type")
                }
            }
        }

        // Progress bar card & Review Application button
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
            Box(
                modifier = Modifier
                    .background(com.example.agenticlender.ui.theme.RoyalBlueGradient)
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Application Completion",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "$completedCount of 8 Steps ($progressPercent%)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progressVal },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onNavigateToReview,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Review Full Application & Summary",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "Application Steps",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        ApplicationStepCard(
            stepNumber = 1,
            title = "Personal & Household Details",
            description = "Contact info, home address, dependants & joint applicant details.",
            status = step1Status,
            onClick = onNavigateToPersonalDetails
        )

        ApplicationStepCard(
            stepNumber = 2,
            title = "Employment & Income",
            description = "Employer name, occupation, gross annual base income & net pay.",
            status = step2Status,
            onClick = onNavigateToEmployment
        )

        ApplicationStepCard(
            stepNumber = 3,
            title = "Existing Debts & Commitments",
            description = "Credit cards, personal loan repayments & current rent/mortgage.",
            status = step3Status,
            onClick = onNavigateToDebtsAndCommitments
        )

        ApplicationStepCard(
            stepNumber = 4,
            title = "Deposit & Assets",
            description = "Available deposit, deposit source & bank account details.",
            status = step4Status,
            onClick = onNavigateToDepositAndAssets
        )

        ApplicationStepCard(
            stepNumber = 5,
            title = "Loan Request (${if (applicationType == "HELOC") "HELOC Terms" else "Mortgage Terms"})",
            description = if (applicationType == "HELOC") "Requested HELOC limit, draw period & home equity available." else "Requested loan amount, desired loan term & rate preference.",
            status = step5Status,
            onClick = onNavigateToLoanRequest
        )

        ApplicationStepCard(
            stepNumber = 6,
            title = "Property Details (${if (applicationType == "HELOC") "HELOC Collateral" else "Property Info"})",
            description = if (applicationType == "HELOC") "Existing 1st mortgage lender, property valuation & location." else "Purchase price, property address, property type & occupancy.",
            status = step6Status,
            onClick = onNavigateToPropertyDetails
        )

        ApplicationStepCard(
            stepNumber = 7,
            title = "Document Upload",
            description = "Passport, 3 payslips, 6 months bank statements & utility bill.",
            status = step7Status,
            onClick = onNavigateToUpload
        )

        ApplicationStepCard(
            stepNumber = 8,
            title = "Consent & Declarations",
            description = "Legal declarations, credit check consent & electronic signature.",
            status = step8Status,
            onClick = onNavigateToConsent
        )
    }
}

// Step card item
@Composable
private fun ApplicationStepCard(
    stepNumber: Int,
    title: String,
    description: String,
    status: StepStatus,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (status == StepStatus.COMPLETED) status.color.copy(alpha = 0.2f)
                        else if (status == StepStatus.IN_PROGRESS) status.color.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (status == StepStatus.COMPLETED) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Completed",
                        tint = status.color,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Text(
                        text = stepNumber.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (status == StepStatus.IN_PROGRESS) status.color else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = status.color.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = status.color,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open Step",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// Sub-screen top header with back arrow
@Composable
fun SubScreenHeader(
    title: String,
    onNavigateBack: () -> Unit,
    stepNumber: Int? = null,
    totalSteps: Int = 8
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            if (stepNumber != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stepNumber.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        if (stepNumber != null && stepNumber in 1..totalSteps) {
            val progressFraction = stepNumber.toFloat() / totalSteps.toFloat()
            val progressPercent = (progressFraction * 100).toInt()
            val remainingSteps = totalSteps - stepNumber

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step $stepNumber of $totalSteps ($progressPercent% Complete)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (remainingSteps > 0) "$remainingSteps ${if (remainingSteps == 1) "step" else "steps"} left" else "Final step!",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

// Guidance label placed above input fields
@Composable
fun InputGuidanceLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 2.dp, top = 2.dp)
    )
}

@Composable
fun rememberDatePicker(onDateSelected: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    return {
        val cal = java.util.Calendar.getInstance()
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formatted = String.format(java.util.Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year)
                onDateSelected(formatted)
            },
            cal.get(java.util.Calendar.YEAR) - 25,
            cal.get(java.util.Calendar.MONTH),
            cal.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }
}

// Step 1: Collects personal details, home address, dependants & joint applicant info
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalDetailsScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val currentUser = FirebaseAuth.getInstance().currentUser
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var dob by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(currentUser?.email ?: "") }
    var streetAddress by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var county by rememberSaveable { mutableStateOf("") }
    var postcode by rememberSaveable { mutableStateOf("") }
    var householdStatus by rememberSaveable { mutableStateOf("") }
    var dependants by rememberSaveable { mutableStateOf("") }

    var isJointApplication by rememberSaveable { mutableStateOf(false) }
    var coFirstName by rememberSaveable { mutableStateOf("") }
    var coLastName by rememberSaveable { mutableStateOf("") }
    var coEmail by rememberSaveable { mutableStateOf("") }
    var coPhone by rememberSaveable { mutableStateOf("") }
    var coDob by rememberSaveable { mutableStateOf("") }
    var coRelationship by rememberSaveable { mutableStateOf("") }

    var isHouseholdExpanded by remember { mutableStateOf(false) }

    val householdOptions = listOf(
        "Homeowner (With Mortgage)",
        "Homeowner (Outright)",
        "Renter",
        "Living with Parents / Family",
        "Other"
    )

    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.firstName.isNotBlank()) firstName = appData.firstName
            if (appData.lastName.isNotBlank()) lastName = appData.lastName
            if (appData.dob.isNotBlank() && appData.dob != "Not provided") dob = appData.dob
            if (appData.phone.isNotBlank() && appData.phone != "Not provided") phone = appData.phone
            if (appData.email.isNotBlank()) email = appData.email
            if (appData.streetAddress.isNotBlank()) streetAddress = appData.streetAddress
            if (appData.city.isNotBlank()) city = appData.city
            if (appData.county.isNotBlank()) county = appData.county
            if (appData.postcode.isNotBlank()) postcode = appData.postcode
            if (appData.householdStatus.isNotBlank() && appData.householdStatus != "Not specified") householdStatus = appData.householdStatus
            if (appData.dependants.isNotBlank() && appData.dependants != "0") dependants = appData.dependants

            isJointApplication = appData.isJointApplication
            if (appData.coFirstName.isNotBlank()) coFirstName = appData.coFirstName
            if (appData.coLastName.isNotBlank()) coLastName = appData.coLastName
            if (appData.coEmail.isNotBlank()) coEmail = appData.coEmail
            if (appData.coPhone.isNotBlank()) coPhone = appData.coPhone
            if (appData.coDob.isNotBlank()) coDob = appData.coDob
            if (appData.coRelationship.isNotBlank()) coRelationship = appData.coRelationship
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val combinedAddress = listOf(streetAddress, city, county, postcode).filter { it.isNotBlank() }.joinToString(", ")
        val data = hashMapOf(
            "firstName" to firstName.trim(),
            "lastName" to lastName.trim(),
            "dob" to dob.trim(),
            "phone" to phone.trim(),
            "email" to email.trim(),
            "streetAddress" to streetAddress.trim(),
            "city" to city.trim(),
            "county" to county.trim(),
            "postcode" to postcode.trim(),
            "address" to combinedAddress,
            "householdStatus" to householdStatus.trim(),
            "dependants" to dependants.trim(),
            "isJointApplication" to isJointApplication,
            "coRelationship" to coRelationship.trim(),
            "coFirstName" to coFirstName.trim(),
            "coLastName" to coLastName.trim(),
            "coEmail" to coEmail.trim(),
            "coPhone" to coPhone.trim(),
            "coDob" to coDob.trim()
        )
        val userUpdates = hashMapOf(
            "firstName" to firstName.trim(),
            "lastName" to lastName.trim(),
            "fullName" to "${firstName.trim()} ${lastName.trim()}".trim(),
            "email" to email.trim(),
            "phone" to phone.trim(),
            "dob" to dob.trim(),
            "address" to combinedAddress
        )
        viewModel.savePersonalDetails(data, userUpdates) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Personal Details",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 1
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        OutlinedTextField(
            value = firstName,
            onValueChange = { firstName = it },
            label = { Text("First Name") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = lastName,
            onValueChange = { lastName = it },
            label = { Text("Last Name") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        InputGuidanceLabel("Date of Birth: Tap the calendar icon to select your birth date.")
        val dobPicker = rememberDatePicker {
            dob = it
        }
        OutlinedTextField(
            value = dob,
            onValueChange = { dob = it },
            readOnly = true,
            label = { Text("Date of Birth (DD/MM/YYYY)") },
            trailingIcon = {
                IconButton(onClick = dobPicker) {
                    Icon(Icons.Default.DateRange, contentDescription = "Select Date")
                }
            },
            enabled = !isReadOnly,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { if (!isReadOnly) dobPicker() }
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone Number") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        InputGuidanceLabel("Street Address: Enter street name and house/apartment number.")
        OutlinedTextField(
            value = streetAddress,
            onValueChange = { streetAddress = it },
            label = { Text("Street Address") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("Town / City") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = county,
                onValueChange = { county = it },
                label = { Text("County") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.weight(1f)
            )
        }
        InputGuidanceLabel("Eircode / Postcode: Enter your postal code or Eircode.")
        OutlinedTextField(
            value = postcode,
            onValueChange = { postcode = it },
            label = { Text("Eircode / Postcode") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )
        InputGuidanceLabel("Household Status: Select your residential standing.")
        ExposedDropdownMenuBox(
            expanded = isHouseholdExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isHouseholdExpanded = !isHouseholdExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = householdStatus,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("Household Status") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isHouseholdExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isHouseholdExpanded,
                onDismissRequest = { isHouseholdExpanded = false }
            ) {
                householdOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text = option) },
                        onClick = {
                            householdStatus = option
                            isHouseholdExpanded = false
                        }
                    )
                }
            }
        }
        InputGuidanceLabel("Enter the total number of children or family members who rely on you financially.")
        OutlinedTextField(
            value = dependants,
            onValueChange = { dependants = it },
            label = { Text("Number of Dependants") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Is this a Joint Application?", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = isJointApplication,
                onCheckedChange = { isJointApplication = it },
                enabled = !isReadOnly
            )
        }

        if (isJointApplication) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Co-Applicant Information",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            OutlinedTextField(
                value = coFirstName,
                onValueChange = { coFirstName = it },
                label = { Text("Co-Applicant First Name") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = coLastName,
                onValueChange = { coLastName = it },
                label = { Text("Co-Applicant Last Name") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = coDob,
                onValueChange = { coDob = it },
                label = { Text("Co-Applicant DOB (DD/MM/YYYY)") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = coPhone,
                onValueChange = { coPhone = it },
                label = { Text("Co-Applicant Phone") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = coEmail,
                onValueChange = { coEmail = it },
                label = { Text("Co-Applicant Email") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 2: Collects employer name, occupation, annual income & net take-home pay
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmploymentAndIncomeScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var employerName by rememberSaveable { mutableStateOf("") }
    var jobTitle by rememberSaveable { mutableStateOf("") }
    var employmentType by rememberSaveable { mutableStateOf("") }
    var yearsAtEmployer by rememberSaveable { mutableStateOf("") }
    var grossAnnualIncome by rememberSaveable { mutableStateOf("") }
    var additionalIncome by rememberSaveable { mutableStateOf("") }
    var netMonthlyIncome by rememberSaveable { mutableStateOf("") }

    var isDropdownExpanded by remember { mutableStateOf(false) }

    val employmentOptions = listOf(
        "Full-time Employed",
        "Part-time Employed",
        "Self-employed",
        "Contractor / Temporary",
        "Retired",
        "Unemployed"
    )

    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.employerName.isNotBlank()) employerName = appData.employerName
            if (appData.jobTitle.isNotBlank()) jobTitle = appData.jobTitle
            if (appData.employmentType.isNotBlank()) employmentType = appData.employmentType
            if (appData.yearsAtEmployer.isNotBlank()) yearsAtEmployer = appData.yearsAtEmployer
            if (appData.grossAnnualIncome.isNotBlank()) grossAnnualIncome = appData.grossAnnualIncome
            if (appData.additionalIncome.isNotBlank()) additionalIncome = appData.additionalIncome
            if (appData.netMonthlyIncome.isNotBlank()) netMonthlyIncome = appData.netMonthlyIncome
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "employerName" to employerName.trim(),
            "jobTitle" to jobTitle.trim(),
            "employmentType" to employmentType.trim(),
            "yearsAtEmployer" to yearsAtEmployer.trim(),
            "grossAnnualIncome" to grossAnnualIncome.trim(),
            "additionalIncome" to additionalIncome.trim(),
            "netMonthlyIncome" to netMonthlyIncome.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Employment & Income",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 2
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        InputGuidanceLabel("Employer Name: Enter current employer or business name if self-employed.")
        OutlinedTextField(
            value = employerName,
            onValueChange = { employerName = it },
            label = { Text("Employer Name / Business Name") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Job Title / Position: Enter your title or primary occupation.")
        OutlinedTextField(
            value = jobTitle,
            onValueChange = { jobTitle = it },
            label = { Text("Job Title / Occupation") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Employment Type: Select your current work contract status.")
        ExposedDropdownMenuBox(
            expanded = isDropdownExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isDropdownExpanded = !isDropdownExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = employmentType,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("Employment Status") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isDropdownExpanded,
                onDismissRequest = { isDropdownExpanded = false }
            ) {
                employmentOptions.forEach { status ->
                    DropdownMenuItem(
                        text = { Text(text = status) },
                        onClick = {
                            employmentType = status
                            isDropdownExpanded = false
                        }
                    )
                }
            }
        }

        InputGuidanceLabel("Length of Service: How many years have you been with your current employer?")
        OutlinedTextField(
            value = yearsAtEmployer,
            onValueChange = { yearsAtEmployer = it },
            label = { Text("Years at Current Employer") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Gross Annual Base Salary: Enter your yearly income before tax.")
        OutlinedTextField(
            value = grossAnnualIncome,
            onValueChange = { grossAnnualIncome = it },
            label = { Text("Gross Annual Salary / Income (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Additional Annual Income: Bonuses, commission, overtime, or rental income.")
        OutlinedTextField(
            value = additionalIncome,
            onValueChange = { additionalIncome = it },
            label = { Text("Additional Annual Income (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Net Monthly Take-Home Pay: Total net pay after tax deposited into your bank account each month.")
        OutlinedTextField(
            value = netMonthlyIncome,
            onValueChange = { netMonthlyIncome = it },
            label = { Text("Net Monthly Income (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 3: Collects existing debt commitments, loan repayments & rent or mortgage expenses
@Composable
fun DebtsAndCommitmentsScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var creditCardLimit by rememberSaveable { mutableStateOf("") }
    var existingLoanRepayment by rememberSaveable { mutableStateOf("") }
    var rentOrMortgage by rememberSaveable { mutableStateOf("") }
    var otherMonthlyCommitments by rememberSaveable { mutableStateOf("") }
    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.creditCardLimit.isNotBlank()) creditCardLimit = appData.creditCardLimit
            if (appData.existingLoanRepayment.isNotBlank()) existingLoanRepayment = appData.existingLoanRepayment
            if (appData.rentOrMortgage.isNotBlank()) rentOrMortgage = appData.rentOrMortgage
            if (appData.otherMonthlyCommitments.isNotBlank()) otherMonthlyCommitments = appData.otherMonthlyCommitments
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "creditCardLimit" to creditCardLimit.trim(),
            "existingLoanRepayment" to existingLoanRepayment.trim(),
            "rentOrMortgage" to rentOrMortgage.trim(),
            "otherMonthlyCommitments" to otherMonthlyCommitments.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Debts & Commitments",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 3
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        InputGuidanceLabel("Enter the combined total credit limit across all active credit cards you hold (even if you pay them off monthly).")
        OutlinedTextField(
            value = creditCardLimit,
            onValueChange = { creditCardLimit = it },
            label = { Text("Total Credit Card Limits (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter your total monthly repayments for any active personal loans, car finance, or store cards.")
        OutlinedTextField(
            value = existingLoanRepayment,
            onValueChange = { existingLoanRepayment = it },
            label = { Text("Personal / Car Loan Monthly Repayments (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter how much you pay each month for your current housing (rent or existing mortgage payment).")
        OutlinedTextField(
            value = rentOrMortgage,
            onValueChange = { rentOrMortgage = it },
            label = { Text("Current Monthly Rent or Existing Mortgage (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter any recurring monthly expenses such as child maintenance, alimony, or court-ordered payments.")
        OutlinedTextField(
            value = otherMonthlyCommitments,
            onValueChange = { otherMonthlyCommitments = it },
            label = { Text("Other Monthly Expenses (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 4: Collects available deposit amount, source of deposit & primary bank name
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositAndAssetsScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var depositAmount by rememberSaveable { mutableStateOf("") }
    var depositSource by rememberSaveable { mutableStateOf("") }
    var assetsValue by rememberSaveable { mutableStateOf("") }
    var primaryBank by rememberSaveable { mutableStateOf("") }

    var isDropdownExpanded by remember { mutableStateOf(false) }

    val depositSources = listOf(
        "Personal Savings",
        "Gift from Family",
        "First-Time Buyer Grant / Help to Buy",
        "Inheritance",
        "Sale of Asset / Property"
    )

    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.depositAmount.isNotBlank()) depositAmount = appData.depositAmount
            if (appData.depositSource.isNotBlank()) depositSource = appData.depositSource
            if (appData.assetsValue.isNotBlank()) assetsValue = appData.assetsValue
            if (appData.primaryBank.isNotBlank()) primaryBank = appData.primaryBank
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "depositAmount" to depositAmount.trim(),
            "depositSource" to depositSource.trim(),
            "assetsValue" to assetsValue.trim(),
            "primaryBank" to primaryBank.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Deposit & Assets",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 4
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        InputGuidanceLabel("Enter the total cash savings or gift funds you have ready to put toward purchasing the property.")
        OutlinedTextField(
            value = depositAmount,
            onValueChange = { depositAmount = it },
            label = { Text("Available Deposit Amount (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Select where your deposit money comes from (e.g., Personal Savings, Family Gift, Equity release).")
        ExposedDropdownMenuBox(
            expanded = isDropdownExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isDropdownExpanded = !isDropdownExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = depositSource,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("Source of Deposit") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isDropdownExpanded,
                onDismissRequest = { isDropdownExpanded = false }
            ) {
                depositSources.forEach { source ->
                    DropdownMenuItem(
                        text = { Text(text = source) },
                        onClick = {
                            depositSource = source
                            isDropdownExpanded = false
                        }
                    )
                }
            }
        }

        InputGuidanceLabel("Enter the estimated total value of other assets you own, such as other properties, vehicles, or investments.")
        OutlinedTextField(
            value = assetsValue,
            onValueChange = { assetsValue = it },
            label = { Text("Total Other Assets Value (Stocks, Investments) (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter the name of your main banking institution where your salary is deposited and savings are kept.")
        OutlinedTextField(
            value = primaryBank,
            onValueChange = { primaryBank = it },
            label = { Text("Primary Bank Name") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 5: Collects requested loan amount, term, and rate preference for Mortgage or HELOC
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanRequestScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var applicationType by remember { mutableStateOf("Mortgage") }

    var loanAmount by rememberSaveable { mutableStateOf("") }
    var loanPurpose by rememberSaveable { mutableStateOf("") }
    var loanTermYears by rememberSaveable { mutableStateOf("") }
    var rateType by rememberSaveable { mutableStateOf("") }

    var existingFirstMortgageBalance by rememberSaveable { mutableStateOf("") }
    var estimatedHomeEquity by rememberSaveable { mutableStateOf("") }
    var requestedCreditLimit by rememberSaveable { mutableStateOf("") }
    var drawPeriodYears by rememberSaveable { mutableStateOf("") }

    var isPurposeExpanded by remember { mutableStateOf(false) }
    var isRateExpanded by remember { mutableStateOf(false) }
    var isDrawPeriodExpanded by remember { mutableStateOf(false) }

    val loanPurposes = listOf(
        "First-Time Home Purchase",
        "Move / Next Home Purchase",
        "Refinance / Switcher",
        "Equity Release"
    )

    val rateTypes = listOf(
        "Fixed Rate",
        "Variable Rate",
        "Split Rate"
    )

    val drawPeriods = listOf(
        "5 Years",
        "10 Years",
        "15 Years"
    )

    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.applicationType.isNotBlank()) applicationType = appData.applicationType
            if (appData.loanAmount.isNotBlank()) loanAmount = appData.loanAmount
            if (appData.loanPurpose.isNotBlank()) loanPurpose = appData.loanPurpose
            if (appData.loanTermYears.isNotBlank()) loanTermYears = appData.loanTermYears
            if (appData.rateType.isNotBlank()) rateType = appData.rateType

            if (appData.existingFirstMortgageBalance.isNotBlank()) existingFirstMortgageBalance = appData.existingFirstMortgageBalance
            if (appData.estimatedHomeEquity.isNotBlank()) estimatedHomeEquity = appData.estimatedHomeEquity
            if (appData.requestedCreditLimit.isNotBlank()) requestedCreditLimit = appData.requestedCreditLimit
            if (appData.drawPeriodYears.isNotBlank()) drawPeriodYears = appData.drawPeriodYears
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "applicationType" to applicationType,
            "loanAmount" to loanAmount.trim(),
            "loanPurpose" to loanPurpose.trim(),
            "loanTermYears" to loanTermYears.trim(),
            "rateType" to rateType.trim(),
            "existingFirstMortgageBalance" to existingFirstMortgageBalance.trim(),
            "estimatedHomeEquity" to estimatedHomeEquity.trim(),
            "requestedCreditLimit" to requestedCreditLimit.trim(),
            "drawPeriodYears" to drawPeriodYears.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Loan Request ($applicationType)",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 5
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        if (applicationType == "HELOC") {
            InputGuidanceLabel("Enter the remaining balance owed on your current primary mortgage.")
            OutlinedTextField(
                value = existingFirstMortgageBalance,
                onValueChange = { existingFirstMortgageBalance = it },
                label = { Text("Existing 1st Mortgage Balance (€)") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )

            InputGuidanceLabel("Enter the difference between your home's market value and your existing mortgage balance.")
            OutlinedTextField(
                value = estimatedHomeEquity,
                onValueChange = { estimatedHomeEquity = it },
                label = { Text("Estimated Current Home Equity (€)") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )

            InputGuidanceLabel("Enter the maximum revolving line of credit amount you wish to draw against your home equity.")
            OutlinedTextField(
                value = requestedCreditLimit,
                onValueChange = { requestedCreditLimit = it },
                label = { Text("Requested HELOC Credit Limit (€)") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )

            InputGuidanceLabel("Select your preferred draw period duration.")
            ExposedDropdownMenuBox(
                expanded = isDrawPeriodExpanded && !isReadOnly,
                onExpandedChange = { if (!isReadOnly) isDrawPeriodExpanded = !isDrawPeriodExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = drawPeriodYears,
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isReadOnly,
                    label = { Text("Draw Period Preference") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDrawPeriodExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = isDrawPeriodExpanded,
                    onDismissRequest = { isDrawPeriodExpanded = false }
                ) {
                    drawPeriods.forEach { period ->
                        DropdownMenuItem(
                            text = { Text(text = period) },
                            onClick = {
                                drawPeriodYears = period
                                isDrawPeriodExpanded = false
                            }
                        )
                    }
                }
            }
        } else {
            InputGuidanceLabel("Enter the total sum of money you need to borrow from the lender to purchase the property.")
            OutlinedTextField(
                value = loanAmount,
                onValueChange = { loanAmount = it },
                label = { Text("Requested Loan Amount (€)") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )

            InputGuidanceLabel("Select why you are taking out this loan (e.g., Purchasing a new home, Refinancing, Home Improvement).")
            ExposedDropdownMenuBox(
                expanded = isPurposeExpanded && !isReadOnly,
                onExpandedChange = { if (!isReadOnly) isPurposeExpanded = !isPurposeExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = loanPurpose,
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isReadOnly,
                    label = { Text("Purpose of Loan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isPurposeExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = isPurposeExpanded,
                    onDismissRequest = { isPurposeExpanded = false }
                ) {
                    loanPurposes.forEach { purpose ->
                        DropdownMenuItem(
                            text = { Text(text = purpose) },
                            onClick = {
                                loanPurpose = purpose
                                isPurposeExpanded = false
                            }
                        )
                    }
                }
            }
        }

        InputGuidanceLabel("Enter how many years you want the loan repayment period to last (e.g., 25 or 30 years).")
        OutlinedTextField(
            value = loanTermYears,
            onValueChange = { loanTermYears = it },
            label = { Text("Desired Loan Term (Years)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Choose whether you want a Fixed interest rate (stable payments) or Variable rate (fluctuates with market).")
        ExposedDropdownMenuBox(
            expanded = isRateExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isRateExpanded = !isRateExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = rateType,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("Rate Preference") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isRateExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isRateExpanded,
                onDismissRequest = { isRateExpanded = false }
            ) {
                rateTypes.forEach { type ->
                    DropdownMenuItem(
                        text = { Text(text = type) },
                        onClick = {
                            rateType = type
                            isRateExpanded = false
                        }
                    )
                }
            }
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 6: Property Details
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertyDetailsScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var applicationType by remember { mutableStateOf("Mortgage") }
    var purchasePrice by rememberSaveable { mutableStateOf("") }
    var propertyAddress by rememberSaveable { mutableStateOf("") }
    var eircode by rememberSaveable { mutableStateOf("") }
    var propertyType by rememberSaveable { mutableStateOf("") }
    var occupancyType by rememberSaveable { mutableStateOf("") }
    var existingMortgageLender by rememberSaveable { mutableStateOf("") }
    var berRating by rememberSaveable { mutableStateOf("") }

    var isTypeExpanded by remember { mutableStateOf(false) }
    var isOccupancyExpanded by remember { mutableStateOf(false) }
    var isBerExpanded by remember { mutableStateOf(false) }

    val propertyTypes = listOf(
        "Detached House",
        "Semi-Detached",
        "Terraced",
        "Apartment / Flat",
        "Duplex",
        "Land / Site"
    )

    val occupancyTypes = listOf(
        "Primary Residence",
        "Second / Holiday Home",
        "Investment / Buy-to-Let"
    )

    val berOptions = listOf(
        "A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3", "D1", "D2", "E1", "E2", "F", "G", "Exempt / Pending"
    )

    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            if (appData.applicationType.isNotBlank()) applicationType = appData.applicationType
            if (appData.purchasePrice.isNotBlank()) purchasePrice = appData.purchasePrice
            if (appData.propertyAddress.isNotBlank()) propertyAddress = appData.propertyAddress
            if (appData.eircode.isNotBlank()) eircode = appData.eircode
            if (appData.propertyType.isNotBlank()) propertyType = appData.propertyType
            if (appData.occupancyType.isNotBlank()) occupancyType = appData.occupancyType
            if (appData.existingMortgageLender.isNotBlank()) existingMortgageLender = appData.existingMortgageLender
            if (appData.berRating.isNotBlank()) berRating = appData.berRating
            hasInitialized = true
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "applicationType" to applicationType,
            "purchasePrice" to purchasePrice.trim(),
            "estimatedHomeValue" to purchasePrice.trim(),
            "propertyAddress" to propertyAddress.trim(),
            "eircode" to eircode.trim().uppercase(),
            "propertyType" to propertyType.trim(),
            "occupancyType" to occupancyType.trim(),
            "existingMortgageLender" to existingMortgageLender.trim(),
            "berRating" to berRating.trim(),
            "ber" to berRating.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Property Details ($applicationType)",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 6
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. This section cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        InputGuidanceLabel("Enter the agreed purchase price or independent professional valuation of the property.")
        OutlinedTextField(
            value = purchasePrice,
            onValueChange = { purchasePrice = it },
            label = { Text(if (applicationType == "HELOC") "Estimated Home Valuation (€)" else "Purchase Price / Estimated Valuation (€)") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter the exact street address and location of the property you are purchasing or securing.")
        OutlinedTextField(
            value = propertyAddress,
            onValueChange = { propertyAddress = it },
            label = { Text("Property Address") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        InputGuidanceLabel("Enter the unique 7-character Property Eircode (e.g. D02 X285) for the property.")
        OutlinedTextField(
            value = eircode,
            onValueChange = { eircode = it },
            label = { Text("Property Eircode") },
            placeholder = { Text("e.g. D02 X285") },
            singleLine = true,
            enabled = !isReadOnly,
            modifier = Modifier.fillMaxWidth()
        )

        if (applicationType == "HELOC") {
            InputGuidanceLabel("Enter the name of the financial institution holding your first mortgage.")
            OutlinedTextField(
                value = existingMortgageLender,
                onValueChange = { existingMortgageLender = it },
                label = { Text("Existing 1st Mortgage Lender Name") },
                singleLine = true,
                enabled = !isReadOnly,
                modifier = Modifier.fillMaxWidth()
            )
        }

        InputGuidanceLabel("Select the physical building style (e.g., Detached House, Apartment, Townhouse).")
        ExposedDropdownMenuBox(
            expanded = isTypeExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isTypeExpanded = !isTypeExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = propertyType,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("Property Type") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isTypeExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isTypeExpanded,
                onDismissRequest = { isTypeExpanded = false }
            ) {
                propertyTypes.forEach { type ->
                    DropdownMenuItem(
                        text = { Text(text = type) },
                        onClick = {
                            propertyType = type
                            isTypeExpanded = false
                            saveDraft()
                        }
                    )
                }
            }
        }

        if (applicationType == "Mortgage") {
            InputGuidanceLabel("Choose whether you will live in the property as your Primary Residence or rent it out as an Investment.")
            ExposedDropdownMenuBox(
                expanded = isOccupancyExpanded && !isReadOnly,
                onExpandedChange = { if (!isReadOnly) isOccupancyExpanded = !isOccupancyExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = occupancyType,
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isReadOnly,
                    label = { Text("Occupancy Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isOccupancyExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = isOccupancyExpanded,
                    onDismissRequest = { isOccupancyExpanded = false }
                ) {
                    occupancyTypes.forEach { occupancy ->
                        DropdownMenuItem(
                            text = { Text(text = occupancy) },
                            onClick = {
                                occupancyType = occupancy
                                isOccupancyExpanded = false
                                saveDraft()
                            }
                        )
                    }
                }
            }
        }

        InputGuidanceLabel("Building Energy Rating (BER): Homes rated A1 to B3 qualify for our 0.25% Green Mortgage APR discount! 🌱")
        ExposedDropdownMenuBox(
            expanded = isBerExpanded && !isReadOnly,
            onExpandedChange = { if (!isReadOnly) isBerExpanded = !isBerExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = berRating,
                onValueChange = {},
                readOnly = true,
                enabled = !isReadOnly,
                label = { Text("BER Rating (Building Energy Rating)") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isBerExpanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isBerExpanded,
                onDismissRequest = { isBerExpanded = false }
            ) {
                berOptions.forEach { ber ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = ber, fontWeight = FontWeight.Bold)
                                if (listOf("A1", "A2", "A3", "B1", "B2", "B3").contains(ber)) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("🌱 0.25% Green Discount", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2E7D32))
                                }
                            }
                        },
                        onClick = {
                            berRating = ber
                            isBerExpanded = false
                            saveDraft()
                        }
                    )
                }
            }
        }

        if (listOf("A1", "A2", "A3", "B1", "B2", "B3").contains(berRating.uppercase())) {
            Surface(
                color = Color(0xFFE8F5E9),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFA5D6A7)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Green Mortgage Eligible",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "🌱 Green Mortgage Qualified! Your BER $berRating rating unlocks a 0.25% APR rate discount.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1B5E20),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1.1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Step 7: Document Upload
@Composable
fun DocumentUploadScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateNext: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    val currentUser = auth.currentUser
    val uid = currentUser?.uid ?: ""

    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    val isReadOnly = appData.isApplicationSubmitted

    var isPassportUploaded by rememberSaveable { mutableStateOf(false) }
    var isPayslipUploaded by rememberSaveable { mutableStateOf(false) }
    var isBankStatementUploaded by rememberSaveable { mutableStateOf(false) }
    var isAddressProofUploaded by rememberSaveable { mutableStateOf(false) }
    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    var selectedDocToUpload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showOptionModal by remember { mutableStateOf<Pair<String, String>?>(null) }
    var cameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            isPassportUploaded = appData.isPassportUploaded
            isPayslipUploaded = appData.isPayslipUploaded
            isBankStatementUploaded = appData.isBankStatementUploaded
            isAddressProofUploaded = appData.isAddressProofUploaded
            hasInitialized = true
        }
    }

    val processAndUploadUri: (Uri) -> Unit = { uri ->
        val target = selectedDocToUpload
        if (target != null) {
            val (docId, docTitle) = target
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: "image/jpeg"

            var fileName = "${docTitle.replace(" ", "_")}_Photo.jpg"
            var fileSizeMb = 0.0

            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1) {
                            val queriedName = cursor.getString(nameIndex)
                            if (!queriedName.isNullOrBlank()) fileName = queriedName
                        }
                        if (sizeIndex != -1) {
                            val bytes = cursor.getLong(sizeIndex)
                            fileSizeMb = bytes / (1024.0 * 1024.0)
                        }
                    }
                }
            } catch (_: Exception) {}

            if (fileSizeMb > 10.0) {
                uploadErrorMessage = String.format(Locale.getDefault(), "File size exceeds 10 MB limit! (Selected: %.1f MB)", fileSizeMb)
            } else {
                isUploading = true
                uploadErrorMessage = null

                val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                    .child("documents")
                    .child(uid)
                    .child("${docId}_${System.currentTimeMillis()}_$fileName")

                storageRef.putFile(uri)
                    .addOnSuccessListener {
                        storageRef.downloadUrl.addOnSuccessListener { uriRes: Uri ->
                            isUploading = false
                            val downloadUrl = uriRes.toString()
                            val formattedSize = if (fileSizeMb > 0) String.format(Locale.getDefault(), "%.1f MB", fileSizeMb) else "1.8 MB"

                            val docData = hashMapOf<String, Any?>(
                                "id" to docId,
                                "title" to docTitle,
                                "status" to "UPLOADED",
                                "fileName" to fileName,
                                "fileSize" to formattedSize,
                                "fileType" to mimeType,
                                "downloadUrl" to downloadUrl,
                                "uploadedAt" to Timestamp.now(),
                                "rejectionReason" to null
                            )

                            viewModel.saveDocumentMetadata(docId, docData)

                            val flagMap = when (docId) {
                                "passport" -> { isPassportUploaded = true; hashMapOf<String, Any?>("isPassportUploaded" to true) }
                                "payslips" -> { isPayslipUploaded = true; hashMapOf<String, Any?>("isPayslipUploaded" to true) }
                                "bank_statements" -> { isBankStatementUploaded = true; hashMapOf<String, Any?>("isBankStatementUploaded" to true) }
                                "utility_bill" -> { isAddressProofUploaded = true; hashMapOf<String, Any?>("isAddressProofUploaded" to true) }
                                else -> hashMapOf()
                            }
                            if (flagMap.isNotEmpty()) {
                                viewModel.saveDraftData(flagMap)
                            }

                            selectedDocToUpload = null
                            showOptionModal = null
                        }.addOnFailureListener { exc: Exception ->
                            isUploading = false
                            uploadErrorMessage = "Failed to obtain download URL: ${exc.localizedMessage}"
                        }
                    }.addOnFailureListener { exc: Exception ->
                        isUploading = false
                        uploadErrorMessage = "Upload failed: ${exc.localizedMessage}"
                    }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { isSuccess ->
        if (isSuccess && cameraPhotoUri != null) {
            processAndUploadUri(cameraPhotoUri!!)
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            processAndUploadUri(uri)
        }
    }

    fun saveDraft(navigateAfter: Boolean = false, navigateBack: Boolean = false) {
        val data = hashMapOf(
            "isPassportUploaded" to isPassportUploaded,
            "isPayslipUploaded" to isPayslipUploaded,
            "isBankStatementUploaded" to isBankStatementUploaded,
            "isAddressProofUploaded" to isAddressProofUploaded
        )
        viewModel.saveDraftData(data) {
            if (navigateAfter) onNavigateNext()
            if (navigateBack) onNavigateBack()
        }
    }

    val uploadItems = listOf(
        Triple("passport", "Proof of Identity (Passport / Driving License)", isPassportUploaded),
        Triple("payslips", "Income Proof (3 Recent Payslips)", isPayslipUploaded),
        Triple("bank_statements", "6 Months Certified Bank Statements", isBankStatementUploaded),
        Triple("utility_bill", "Proof of Address (Utility Bill / Tax Doc)", isAddressProofUploaded)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Document Upload",
            onNavigateBack = {
                if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 7
        )
        if (isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted — Read-Only Mode. Documents cannot be modified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        InputGuidanceLabel("Tap upload to take a photo using your camera or choose a photo from your gallery for each required document.")

        Spacer(modifier = Modifier.height(4.dp))

        if (isUploading) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Uploading document to Firebase Storage...", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        uploadItems.forEach { (docId, docTitle, isUploaded) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isUploaded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isUploaded) Icons.Default.CheckCircle else Icons.Default.UploadFile,
                        contentDescription = "Upload",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(docTitle, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isUploaded) "Uploaded ✅" else "Not uploaded yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUploaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            selectedDocToUpload = docId to docTitle
                            showOptionModal = docId to docTitle
                            uploadErrorMessage = null
                        },
                        enabled = !isReadOnly
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isUploaded) "Re-upload" else "Upload")
                    }
                }
            }
        }

        if (uploadErrorMessage != null) {
            Text(
                text = uploadErrorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isReadOnly) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isReadOnly) {
                OutlinedButton(
                    onClick = { saveDraft(navigateAfter = false) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = { saveDraft(navigateAfter = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = onNavigateNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    // Modal: Choose Upload Source (Camera vs Gallery)
    showOptionModal?.let { (_, title) ->
        AlertDialog(
            onDismissRequest = { showOptionModal = null },
            title = { Text("Upload $title") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text("Select how you want to capture or choose your document:")

                    // Option 1: Take Photo with Camera
                    Button(
                        onClick = {
                            showOptionModal = null
                            try {
                                val photoFile = File.createTempFile("doc_photo_", ".jpg", context.cacheDir)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    photoFile
                                )
                                cameraPhotoUri = uri
                                cameraLauncher.launch(uri)
                            } catch (e: Exception) {
                                uploadErrorMessage = "Could not launch camera: ${e.localizedMessage}"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Take Photo with Camera")
                    }

                    // Option 2: Choose Photo from Gallery
                    OutlinedButton(
                        onClick = {
                            showOptionModal = null
                            galleryPickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose Photo from Gallery")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showOptionModal = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Step 8: Consent & Declarations
@Composable
fun ConsentAndDeclarationsScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onSubmitApplication: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData
    var isSubmitted by rememberSaveable { mutableStateOf(false) }

    var isDataProcessingConsented by rememberSaveable { mutableStateOf(false) }
    var isCreditCheckConsented by rememberSaveable { mutableStateOf(false) }
    var isValuationConsented by rememberSaveable { mutableStateOf(false) }
    var isAiAnalysisConsented by rememberSaveable { mutableStateOf(false) }
    var isTermsAgreed by rememberSaveable { mutableStateOf(false) }
    var signature by rememberSaveable { mutableStateOf("") }

    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var hasInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(appData, uiState.isLoading) {
        if (!hasInitialized && !uiState.isLoading) {
            isSubmitted = appData.isApplicationSubmitted
            isDataProcessingConsented = appData.consentDataProcessing
            isCreditCheckConsented = appData.consentCreditCheck
            isValuationConsented = appData.consentValuation
            isAiAnalysisConsented = appData.consentAiAnalysis
            isTermsAgreed = appData.consentTerms
            if (appData.signature.isNotBlank()) signature = appData.signature
            hasInitialized = true
        }
    }

    fun saveDraft(navigateBack: Boolean = false) {
        val data = hashMapOf(
            "consent_dataProcessing" to isDataProcessingConsented,
            "consent_creditCheck" to isCreditCheckConsented,
            "consent_valuation" to isValuationConsented,
            "consent_aiAnalysis" to isAiAnalysisConsented,
            "consent_terms" to isTermsAgreed,
            "signature" to signature.trim()
        )
        viewModel.saveDraftData(data) {
            if (navigateBack) onNavigateBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubScreenHeader(
            title = "Consent & Declarations",
            onNavigateBack = {
                if (!isSubmitted) saveDraft(navigateBack = true) else onNavigateBack()
            },
            stepNumber = 8
        )
        if (isSubmitted) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Read Only",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Submitted. Your application is under review and cannot be edited.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        InputGuidanceLabel("Read each declaration carefully, check the boxes to consent, and provide your digital signature below.")

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = isDataProcessingConsented,
                onCheckedChange = { isDataProcessingConsented = it },
                enabled = !isSubmitted
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "1. I consent to the collection and processing of my personal & financial data.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = isCreditCheckConsented,
                onCheckedChange = { isCreditCheckConsented = it },
                enabled = !isSubmitted
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "2. I consent to credit reference checks with authorized credit bureaus.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = isValuationConsented,
                onCheckedChange = { isValuationConsented = it },
                enabled = !isSubmitted
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "3. I consent to property valuation, desktop appraisal, and physical inspection.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = isAiAnalysisConsented,
                onCheckedChange = { isAiAnalysisConsented = it },
                enabled = !isSubmitted
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "4. I consent to AI automated eligibility analysis & risk score deliberation.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = isTermsAgreed,
                onCheckedChange = { isTermsAgreed = it },
                enabled = !isSubmitted
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "5. I agree to the Agentic Lender Terms of Service & Privacy Policy.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = signature,
            onValueChange = { signature = it },
            label = { Text("Electronic Signature (Full Legal Name)") },
            singleLine = true,
            enabled = !isSubmitted,
            modifier = Modifier.fillMaxWidth()
        )

        if (validationError != null) {
            Text(
                text = validationError!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.successMessage != null) {
            Text(
                text = uiState.successMessage!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (isSubmitted) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Application Submitted Successfully!",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isSubmitted) saveDraft(navigateBack = true) else onNavigateBack() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            if (!isSubmitted) {
                OutlinedButton(
                    onClick = { saveDraft() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                Button(
                    onClick = {
                        if (!isDataProcessingConsented || !isCreditCheckConsented || !isValuationConsented || !isAiAnalysisConsented || !isTermsAgreed || signature.isBlank()) {
                            validationError = "All 5 mandatory consent options and your electronic signature are required to submit."
                            return@Button
                        }

                        validationError = null
                        val data = hashMapOf(
                            "consent_dataProcessing" to isDataProcessingConsented,
                            "consent_creditCheck" to isCreditCheckConsented,
                            "consent_valuation" to isValuationConsented,
                            "consent_aiAnalysis" to isAiAnalysisConsented,
                            "consent_terms" to isTermsAgreed,
                            "signature" to signature.trim()
                        )
                        viewModel.submitApplication(data) {
                            isSubmitted = true
                            onSubmitApplication()
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text("Submit App")
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(2f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Submitted 🔒 (Applied)",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Review Application Screen
@Composable
fun ReviewApplicationScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToConsent: () -> Unit = {},
    onEditPersonalDetails: () -> Unit = {},
    onEditEmployment: () -> Unit = {},
    onEditDebts: () -> Unit = {},
    onEditDeposit: () -> Unit = {},
    onEditLoanRequest: () -> Unit = {},
    onEditPropertyDetails: () -> Unit = {},
    onEditDocuments: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData

    val isSec1Complete = uiState.step1Status == StepStatus.COMPLETED
    val isSec2Complete = uiState.step2Status == StepStatus.COMPLETED
    val isSec3Complete = uiState.step3Status == StepStatus.COMPLETED
    val isSec4Complete = uiState.step4Status == StepStatus.COMPLETED
    val isSec5Complete = uiState.step5Status == StepStatus.COMPLETED
    val isSec6Complete = uiState.step6Status == StepStatus.COMPLETED
    val isSec7Complete = uiState.step7Status == StepStatus.COMPLETED
    val allComplete = isSec1Complete && isSec2Complete && isSec3Complete && isSec4Complete && isSec5Complete && isSec6Complete && isSec7Complete

    val nameSummary = if (appData.firstName.isNotBlank()) "${appData.firstName} ${appData.lastName}".trim() else "Pending Input"
    val emailSummary = appData.email.ifBlank { "Pending Input" }
    val phoneSummary = appData.phone.ifBlank { "Pending Input" }

    val employmentSummary = if (appData.employerName.isNotBlank()) "${appData.employerName} (${appData.jobTitle})" else "Pending Input"
    val incomeSummary = if (appData.grossAnnualIncome.isNotBlank()) "Gross: €${appData.grossAnnualIncome} / yr • Net: €${appData.netMonthlyIncome.ifBlank { "0" }} / mo" else "Pending Input"

    val debtsSummary = if (appData.rentOrMortgage.isNotBlank() || appData.creditCardLimit.isNotBlank()) "Rent/Mortgage: €${appData.rentOrMortgage.ifBlank { "0" }} / mo • Loans: €${appData.existingLoanRepayment.ifBlank { "0" }} / mo" else "Pending Input"
    val depositSummary = if (appData.depositAmount.isNotBlank()) "Deposit: €${appData.depositAmount} (${appData.depositSource.ifBlank { "Savings" }}) • Bank: ${appData.primaryBank}" else "Pending Input"
    val loanSummary = if (appData.loanAmount.isNotBlank() || appData.requestedCreditLimit.isNotBlank()) "Amount: €${appData.loanAmount.ifBlank { appData.requestedCreditLimit }} • Term: ${appData.loanTermYears.ifBlank { appData.drawPeriodYears }.ifBlank { "30" }} yrs • Rate: ${appData.rateType.ifBlank { "Fixed" }}" else "Pending Input"
    val berSummary = if (appData.berRating.isNotBlank()) " • BER: ${appData.berRating} ${if (listOf("A1", "A2", "A3", "B1", "B2", "B3").contains(appData.berRating.uppercase())) "(🌱 Green Discount)" else ""}" else ""
    val eircodeSummary = if (appData.eircode.isNotBlank()) " (${appData.eircode})" else ""
    val propertySummary = if (appData.purchasePrice.isNotBlank() || appData.propertyAddress.isNotBlank()) "Valuation: €${appData.purchasePrice.ifBlank { "0" }} • Address: ${appData.propertyAddress}$eircodeSummary$berSummary" else "Pending Input"
    val docSummary = "${listOf(appData.isPassportUploaded, appData.isPayslipUploaded, appData.isBankStatementUploaded, appData.isAddressProofUploaded).count { it }} Documents Verified"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubScreenHeader("Review Full Application", onNavigateBack)
        Text("Review all application details before final consent and submission. Tap Edit to fix any section.")

        if (!allComplete) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.WarningAmber, contentDescription = "Warning", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "⚠️ Incomplete Application: You can review and edit any section. Please complete remaining required items before final submission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Section 1: Personal Details
        ReviewSectionCard(
            sectionTitle = "1. Personal & Household Details",
            isComplete = isSec1Complete,
            detailsText = "Name: $nameSummary\nEmail: $emailSummary\nPhone: $phoneSummary",
            onEditClick = onEditPersonalDetails
        )

        // Section 2: Employment & Income
        ReviewSectionCard(
            sectionTitle = "2. Employment & Income",
            isComplete = isSec2Complete,
            detailsText = "Employer: $employmentSummary\nIncome: $incomeSummary",
            onEditClick = onEditEmployment
        )

        // Section 3: Debts & Commitments
        ReviewSectionCard(
            sectionTitle = "3. Debts & Commitments",
            isComplete = isSec3Complete,
            detailsText = debtsSummary,
            onEditClick = onEditDebts
        )

        // Section 4: Deposit & Assets
        ReviewSectionCard(
            sectionTitle = "4. Deposit & Assets",
            isComplete = isSec4Complete,
            detailsText = depositSummary,
            onEditClick = onEditDeposit
        )

        // Section 5: Loan Request
        ReviewSectionCard(
            sectionTitle = "5. Loan Request",
            isComplete = isSec5Complete,
            detailsText = loanSummary,
            onEditClick = onEditLoanRequest
        )

        // Section 6: Property Details
        ReviewSectionCard(
            sectionTitle = "6. Property Details",
            isComplete = isSec6Complete,
            detailsText = propertySummary,
            onEditClick = onEditPropertyDetails
        )

        // Section 7: Document Upload Status
        ReviewSectionCard(
            sectionTitle = "7. Uploaded Documents",
            isComplete = isSec7Complete,
            detailsText = docSummary,
            onEditClick = onEditDocuments
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.weight(1f)
            ) {
                Text("Back")
            }
            Button(
                onClick = onNavigateToConsent,
                modifier = Modifier.weight(1.5f),
                enabled = true
            ) {
                Text("Proceed to Declarations")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// Helper card for review screen section summary with Edit button & status badge
@Composable
private fun ReviewSectionCard(
    sectionTitle: String,
    isComplete: Boolean,
    detailsText: String,
    onEditClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = sectionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Surface(
                    color = if (isComplete) Color(0xFF43A047).copy(alpha = 0.15f) else Color(0xFFE53935).copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isComplete) "Complete" else "Action Required",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isComplete) Color(0xFF43A047) else Color(0xFFE53935),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = detailsText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onEditClick) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        }
    }
}
