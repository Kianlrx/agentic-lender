package com.example.agenticlender.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agenticlender.ui.theme.RoyalBlueGradient
import com.example.agenticlender.ui.viewmodel.ApplicationViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ApplicationTrackerScreen(
    viewModel: ApplicationViewModel = viewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val currentUser = auth.currentUser
    val uid = currentUser?.uid ?: "default_user_id"

    val uiState by viewModel.uiState.collectAsState()
    val appData = uiState.applicationData

    var documentsCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(uid) {
        db.collection("users").document(uid).collection("documents").get()
            .addOnSuccessListener { snapshot ->
                if (snapshot != null) {
                    documentsCount = snapshot.size()
                }
            }
    }

    val status = appData.status.ifBlank { "Draft" }
    val appType = appData.applicationType.ifBlank { "Mortgage" }
    val loanAmount = appData.loanAmount.ifBlank { appData.requestedCreditLimit.ifBlank { "Not specified" } }
    val isSubmitted = appData.isApplicationSubmitted

    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    val createdDate = appData.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Initial Setup"
    val updatedDate = appData.updatedAt?.toDate()?.let { dateFormat.format(it) } ?: "Recently"
    val submittedDate = if (isSubmitted) {
        appData.submittedAt?.toDate()?.let { dateFormat.format(it) } ?: "Submitted"
    } else {
        "Pending Final Submission"
    }

    fun StepStatus.toInt(): Int = when (this) {
        StepStatus.COMPLETED -> 2
        StepStatus.IN_PROGRESS -> 1
        StepStatus.NOT_STARTED -> 0
    }

    val pStatus = uiState.step1Status.toInt()
    val eStatus = uiState.step2Status.toInt()
    val dStatus = uiState.step3Status.toInt()
    val depStatus = uiState.step4Status.toInt()
    val lStatus = uiState.step5Status.toInt()
    val propStatus = uiState.step6Status.toInt()
    val docStatus = uiState.step7Status.toInt()
    val subStatus = uiState.step8Status.toInt()

    val totalCompleted = listOf(pStatus, eStatus, dStatus, depStatus, lStatus, propStatus, docStatus, subStatus).count { it == 2 }
    val progressPercent = totalCompleted / 8f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Application Data Tracker",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Real-time audit log & progress timeline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Hero Gradient Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
            Box(
                modifier = Modifier
                    .background(RoyalBlueGradient)
                    .padding(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$appType Application",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = status,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Overall Progress",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "${(progressPercent * 100).toInt()}% ($totalCompleted / 8 Steps)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressPercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f)
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.3f))

                    TrackerDetailRow("Target Loan Amount", "€$loanAmount", isWhiteText = true)
                    TrackerDetailRow("Application Created", createdDate, isWhiteText = true)
                    TrackerDetailRow("Last Modified", updatedDate, isWhiteText = true)
                    TrackerDetailRow("Submitted Date", submittedDate, isWhiteText = true)
                }
            }
        }

        Text(
            text = "Application Step Checklist",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TrackerStepItem("1. Personal Details", pStatus)
                TrackerStepItem("2. Employment & Income", eStatus)
                TrackerStepItem("3. Debts & Commitments", dStatus)
                TrackerStepItem("4. Deposit & Assets", depStatus)
                TrackerStepItem("5. Loan Request Terms", lStatus)
                TrackerStepItem("6. Property Details", propStatus)
                TrackerStepItem("7. Document Verification ($documentsCount uploaded)", docStatus)
                TrackerStepItem("8. Consents & Submission", subStatus)
            }
        }

        Text(
            text = "Audit Timeline & Activity Log",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AuditTimelineItem(
                    title = "Application Initialized",
                    time = createdDate,
                    description = "Loan application profile created and synced with Firestore.",
                    status = 2
                )
                AuditTimelineItem(
                    title = "Personal & Household Data",
                    time = if (pStatus == 2) updatedDate else if (pStatus == 1) "In Progress" else "Not Started",
                    description = if (pStatus > 0) "Applicant and household details saved." else "Awaiting personal details completion.",
                    status = pStatus
                )
                AuditTimelineItem(
                    title = "Financial & Underwriting Review",
                    time = if (isSubmitted) submittedDate else "Pending Submission",
                    description = if (isSubmitted) "Underwriter review and AI credit risk evaluation underway." else "Will start once application is submitted.",
                    status = subStatus
                )
            }
        }
    }
}

@Composable
fun TrackerDetailRow(label: String, value: String, isWhiteText: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isWhiteText) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isWhiteText) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun TrackerStepItem(title: String, status: Int) {
    val (statusText, badgeColor, icon) = when (status) {
        2 -> Triple("Complete", MaterialTheme.colorScheme.primary, Icons.Default.Check)
        1 -> Triple("In Progress", MaterialTheme.colorScheme.secondary, Icons.Default.HourglassEmpty)
        else -> Triple("Not Started", MaterialTheme.colorScheme.outline, Icons.Default.Circle)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (status == 2) badgeColor else badgeColor.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (status == 2) MaterialTheme.colorScheme.onPrimary else badgeColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (status > 0) FontWeight.Bold else FontWeight.Normal
            )
        }
        Surface(
            color = badgeColor.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun AuditTimelineItem(title: String, time: String, description: String, status: Int) {
    val nodeColor = when (status) {
        2 -> MaterialTheme.colorScheme.primary
        1 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(nodeColor)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(42.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

