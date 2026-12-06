package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.EmojiSectionLabel
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.components.common.dispatchNestScoutAction
import com.nestscout.a2ui.android.core.catalog.components.common.playfulChipColors
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.contract.catalog.VisitSubmissionStatus
import com.nestscout.a2ui.contract.domain.VisitMode
import com.nestscout.a2ui.contract.domain.VisitTimeSlot
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.VisitRequestSubmission
import com.nestscout.a2ui.contract.schema.ValidationResult

@Composable
fun VisitRequestFormV1(
    propertyId: String,
    propertyTitle: String,
    availableDates: List<String>,
    selectedDate: String,
    selectedTimeSlot: VisitTimeSlot,
    visitorName: String,
    visitorEmail: String,
    notes: String,
    explicitConfirmed: Boolean,
    onDateSelected: (String) -> Unit,
    onTimeSlotSelected: (VisitTimeSlot) -> Unit,
    onVisitorNameChanged: (String) -> Unit,
    onVisitorEmailChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onExplicitConfirmedChanged: (Boolean) -> Unit,
    onConfirmedSubmit: (VisitRequestSubmission) -> Unit,
    modifier: Modifier = Modifier,
) {
    var v1LocalSubmitting by remember(propertyId) { mutableStateOf(false) }
    val effectiveStatus = if (v1LocalSubmitting) VisitSubmissionStatus.SUBMITTING else VisitSubmissionStatus.IDLE

    VisitRequestFormLayout(
        isV2 = false,
        propertyId = propertyId,
        propertyTitle = propertyTitle,
        availableDates = availableDates,
        selectedDate = selectedDate,
        selectedTimeSlot = selectedTimeSlot,
        selectedVisitMode = VisitMode.IN_PERSON,
        visitorName = visitorName,
        visitorEmail = visitorEmail,
        notes = notes,
        explicitConfirmed = explicitConfirmed,
        status = effectiveStatus,
        agencyNote = null,
        onDateSelected = onDateSelected,
        onTimeSlotSelected = onTimeSlotSelected,
        onVisitModeSelected = {},
        onVisitorNameChanged = onVisitorNameChanged,
        onVisitorEmailChanged = onVisitorEmailChanged,
        onNotesChanged = onNotesChanged,
        onExplicitConfirmedChanged = onExplicitConfirmedChanged,
        onConfirmedSubmit = { submission ->
            v1LocalSubmitting = true
            onConfirmedSubmit(submission)
        },
        modifier = modifier,
    )
}

@Composable
fun VisitRequestFormV2(
    propertyId: String,
    propertyTitle: String,
    availableDates: List<String>,
    selectedDate: String,
    selectedTimeSlot: VisitTimeSlot,
    selectedVisitMode: VisitMode,
    visitorName: String,
    visitorEmail: String,
    notes: String,
    explicitConfirmed: Boolean,
    status: VisitSubmissionStatus,
    agencyNote: String?,
    onDateSelected: (String) -> Unit,
    onTimeSlotSelected: (VisitTimeSlot) -> Unit,
    onVisitModeSelected: (VisitMode) -> Unit,
    onVisitorNameChanged: (String) -> Unit,
    onVisitorEmailChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onExplicitConfirmedChanged: (Boolean) -> Unit,
    onConfirmedSubmit: (VisitRequestSubmission) -> Unit,
    modifier: Modifier = Modifier,
) {
    VisitRequestFormLayout(
        isV2 = true,
        propertyId = propertyId,
        propertyTitle = propertyTitle,
        availableDates = availableDates,
        selectedDate = selectedDate,
        selectedTimeSlot = selectedTimeSlot,
        selectedVisitMode = selectedVisitMode,
        visitorName = visitorName,
        visitorEmail = visitorEmail,
        notes = notes,
        explicitConfirmed = explicitConfirmed,
        status = status,
        agencyNote = agencyNote,
        onDateSelected = onDateSelected,
        onTimeSlotSelected = onTimeSlotSelected,
        onVisitModeSelected = onVisitModeSelected,
        onVisitorNameChanged = onVisitorNameChanged,
        onVisitorEmailChanged = onVisitorEmailChanged,
        onNotesChanged = onNotesChanged,
        onExplicitConfirmedChanged = onExplicitConfirmedChanged,
        onConfirmedSubmit = onConfirmedSubmit,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisitRequestFormLayout(
    isV2: Boolean,
    propertyId: String,
    propertyTitle: String,
    availableDates: List<String>,
    selectedDate: String,
    selectedTimeSlot: VisitTimeSlot,
    selectedVisitMode: VisitMode,
    visitorName: String,
    visitorEmail: String,
    notes: String,
    explicitConfirmed: Boolean,
    status: VisitSubmissionStatus,
    agencyNote: String?,
    onDateSelected: (String) -> Unit,
    onTimeSlotSelected: (VisitTimeSlot) -> Unit,
    onVisitModeSelected: (VisitMode) -> Unit,
    onVisitorNameChanged: (String) -> Unit,
    onVisitorEmailChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onExplicitConfirmedChanged: (Boolean) -> Unit,
    onConfirmedSubmit: (VisitRequestSubmission) -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition(if (isV2) "VisitRequestFormV2:$propertyId" else "VisitRequestFormV1:$propertyId")
    val spacing = NestScoutThemeTokens.spacing
    val sanitizer = remember { PayloadSanitizer() }

    val effectiveDate = selectedDate.ifBlank { availableDates.firstOrNull().orEmpty() }
    val candidateSubmission = VisitRequestSubmission(
        propertyId = propertyId,
        preferredDate = effectiveDate,
        timeSlot = selectedTimeSlot,
        visitMode = selectedVisitMode,
        visitorName = visitorName.trim(),
        visitorEmail = visitorEmail.trim(),
        notes = notes.trim(),
        explicitConfirmed = explicitConfirmed,
    )
    val validation = sanitizer.validateVisitSubmission(candidateSubmission)
    val isLockedByStatus = status == VisitSubmissionStatus.SUBMITTING || status == VisitSubmissionStatus.CONFIRMED
    val canSubmit = validation is ValidationResult.Valid && !isLockedByStatus

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isV2) "visit-form-v2-$propertyId" else "visit-form-v1-$propertyId"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            Text(
                text = "📅 Prenota visita · $propertyTitle",
                style = MaterialTheme.typography.titleMedium,
            )

            if (isV2 && !agencyNote.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("visit-agency-note"),
                ) {
                    Text(
                        text = agencyNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(spacing.sm),
                    )
                }
            }

            if (isV2 && status == VisitSubmissionStatus.CONFIRMED) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = NestScoutThemeTokens.accents.mint,
                    modifier = Modifier.fillMaxWidth().testTag("visit-confirmed-banner"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        modifier = Modifier.padding(spacing.md),
                    ) {
                        Text(text = "🎉", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Visita confermata!",
                            style = MaterialTheme.typography.titleMedium,
                            color = NestScoutThemeTokens.accents.onMint,
                        )
                        Text(
                            text = "Richiesta visita confermata per il $effectiveDate.",
                            style = MaterialTheme.typography.labelLarge,
                            color = NestScoutThemeTokens.accents.onMint,
                        )
                    }
                }
            }

            EmojiSectionLabel(emoji = "🗓️", text = "Date certificate disponibili")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                availableDates.forEach { date ->
                    FilterChip(
                        selected = effectiveDate == date,
                        onClick = { onDateSelected(date) },
                        label = { Text(date) },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("visit-date-$date"),
                    )
                }
            }

            EmojiSectionLabel(emoji = "⏰", text = "Fascia oraria")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                VisitTimeSlot.entries.forEach { slot ->
                    FilterChip(
                        selected = selectedTimeSlot == slot,
                        onClick = { onTimeSlotSelected(slot) },
                        label = { Text(timeSlotLabel(slot)) },
                        shape = CircleShape,
                        colors = playfulChipColors(),
                        modifier = Modifier.testTag("visit-slot-${slot.name}"),
                    )
                }
            }

            if (isV2) {
                EmojiSectionLabel(emoji = "🤝", text = "Modalità visita")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    VisitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedVisitMode == mode,
                            onClick = { onVisitModeSelected(mode) },
                            label = { Text(if (mode == VisitMode.IN_PERSON) "🏠 Di persona" else "📹 Videochiamata") },
                            shape = CircleShape,
                            colors = playfulChipColors(),
                            modifier = Modifier.testTag("visit-mode-${mode.name}"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = visitorName,
                onValueChange = onVisitorNameChanged,
                label = { Text("Nome e cognome") },
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                isError = visitorName.isNotBlank() && visitorName.trim().length < 2,
                modifier = Modifier.fillMaxWidth().testTag("visit-name-input"),
            )

            OutlinedTextField(
                value = visitorEmail,
                onValueChange = onVisitorEmailChanged,
                label = { Text("Email di contatto") },
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                isError = visitorEmail.isNotBlank() &&
                    (validation as? ValidationResult.Invalid)?.errors?.any { it.contains("email", ignoreCase = true) } == true,
                modifier = Modifier.fillMaxWidth().testTag("visit-email-input"),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChanged,
                label = { Text("Note opzionali") },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("visit-notes-input"),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                    .padding(end = spacing.sm)
                    .toggleable(
                        value = explicitConfirmed,
                        role = Role.Checkbox,
                        onValueChange = onExplicitConfirmedChanged,
                    )
                    .testTag("visit-explicit-confirm-row"),
            ) {
                Checkbox(
                    checked = explicitConfirmed,
                    onCheckedChange = null,
                    modifier = Modifier.testTag("visit-explicit-confirm-checkbox"),
                )
                Text(
                    text = "Confermo esplicitamente l'invio della richiesta di visita",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (validation is ValidationResult.Invalid && (visitorName.isNotBlank() || visitorEmail.isNotBlank() || explicitConfirmed)) {
                Text(
                    text = validation.errors.first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("visit-validation-hint"),
                )
            }

            Button(
                onClick = {
                    if (sanitizer.validateVisitSubmission(candidateSubmission) is ValidationResult.Valid) {
                        onConfirmedSubmit(candidateSubmission)
                    }
                },
                enabled = canSubmit,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("visit-submit-button"),
            ) {
                Text(
                    text = when (status) {
                        VisitSubmissionStatus.SUBMITTING -> "Invio in corso..."
                        VisitSubmissionStatus.CONFIRMED -> "🎉 Visita confermata"
                        else -> "🚀 Invia richiesta confermata"
                    },
                )
            }
        }
    }
}

private fun timeSlotLabel(slot: VisitTimeSlot): String = when (slot) {
    VisitTimeSlot.MORNING -> "☀️ Mattina"
    VisitTimeSlot.AFTERNOON -> "🌤️ Pomeriggio"
    VisitTimeSlot.EVENING -> "🌙 Sera"
}

private fun submissionToActionMap(submission: VisitRequestSubmission): Map<String, Any?> = mapOf(
    "propertyId" to submission.propertyId,
    "preferredDate" to submission.preferredDate,
    "timeSlot" to submission.timeSlot.name,
    "visitMode" to submission.visitMode.name,
    "visitorName" to submission.visitorName,
    "visitorEmail" to submission.visitorEmail,
    "notes" to submission.notes,
    "explicitConfirmed" to submission.explicitConfirmed,
)

object VisitRequestFormV1A2uiComponent : A2uiComponent {
    private val propertyIdProp = A2uiProperty.string("propertyId", required = true)
    private val propertyTitleProp = A2uiProperty.string("propertyTitle", required = true)
    private val availableDatesProp = A2uiProperty.stringList("availableDates", required = true)
    private val dateBindingProp = A2uiProperty.dynamicString("dateBinding", required = true)
    private val timeSlotBindingProp = A2uiProperty.dynamicString("timeSlotBinding", required = true)
    private val visitorNameBindingProp = A2uiProperty.dynamicString("visitorNameBinding", required = true)
    private val visitorEmailBindingProp = A2uiProperty.dynamicString("visitorEmailBinding", required = true)
    private val notesBindingProp = A2uiProperty.dynamicString("notesBinding", required = true)
    private val explicitConfirmedBindingProp = A2uiProperty.dynamicBoolean("explicitConfirmedBinding", required = true)

    override val name: String = A2uiCatalogIds.V1.VISIT_REQUEST_FORM
    override val description: String = "Certified v1 visit request form requiring explicit user confirmation."
    override val properties: List<A2uiProperty<*>> = listOf(
        propertyIdProp,
        propertyTitleProp,
        availableDatesProp,
        dateBindingProp,
        timeSlotBindingProp,
        visitorNameBindingProp,
        visitorEmailBindingProp,
        notesBindingProp,
        explicitConfirmedBindingProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[propertyIdProp] != null && !properties[availableDatesProp].isNullOrEmpty()

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val dates = properties[availableDatesProp].orEmpty()
        val selectedDate = properties.bind(dateBindingProp) ?: dates.firstOrNull().orEmpty()
        val rawSlot = properties.bind(timeSlotBindingProp) ?: VisitTimeSlot.MORNING.name
        val timeSlot = VisitTimeSlot.entries.firstOrNull { it.name == rawSlot } ?: VisitTimeSlot.MORNING
        val visitorName = properties.bind(visitorNameBindingProp).orEmpty()
        val visitorEmail = properties.bind(visitorEmailBindingProp).orEmpty()
        val notes = properties.bind(notesBindingProp).orEmpty()
        val explicitConfirmed = properties.bind(explicitConfirmedBindingProp) ?: false

        val updateDate = properties.bindUpdater(dateBindingProp)
        val updateSlot = properties.bindUpdater(timeSlotBindingProp)
        val updateName = properties.bindUpdater(visitorNameBindingProp)
        val updateEmail = properties.bindUpdater(visitorEmailBindingProp)
        val updateNotes = properties.bindUpdater(notesBindingProp)
        val updateConfirmed = properties.bindUpdater(explicitConfirmedBindingProp)

        VisitRequestFormV1(
            propertyId = properties[propertyIdProp].orEmpty(),
            propertyTitle = properties[propertyTitleProp].orEmpty(),
            availableDates = dates,
            selectedDate = selectedDate,
            selectedTimeSlot = timeSlot,
            visitorName = visitorName,
            visitorEmail = visitorEmail,
            notes = notes,
            explicitConfirmed = explicitConfirmed,
            onDateSelected = { next -> updateDate?.invoke(next) },
            onTimeSlotSelected = { slot -> updateSlot?.invoke(slot.name) },
            onVisitorNameChanged = { next -> updateName?.invoke(next) },
            onVisitorEmailChanged = { next -> updateEmail?.invoke(next) },
            onNotesChanged = { next -> updateNotes?.invoke(next) },
            onExplicitConfirmedChanged = { next -> updateConfirmed?.invoke(next) },
            onConfirmedSubmit = { submission ->
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.SUBMIT_VISIT,
                    context = submissionToActionMap(submission),
                )
            },
            modifier = modifier,
        )
    }
}

object VisitRequestFormV2A2uiComponent : A2uiComponent {
    private val propertyIdProp = A2uiProperty.string("propertyId", required = true)
    private val propertyTitleProp = A2uiProperty.string("propertyTitle", required = true)
    private val availableDatesProp = A2uiProperty.stringList("availableDates", required = true)
    private val dateBindingProp = A2uiProperty.dynamicString("dateBinding", required = true)
    private val timeSlotBindingProp = A2uiProperty.dynamicString("timeSlotBinding", required = true)
    private val visitModeBindingProp = A2uiProperty.dynamicString("visitModeBinding", required = true)
    private val visitorNameBindingProp = A2uiProperty.dynamicString("visitorNameBinding", required = true)
    private val visitorEmailBindingProp = A2uiProperty.dynamicString("visitorEmailBinding", required = true)
    private val notesBindingProp = A2uiProperty.dynamicString("notesBinding", required = true)
    private val explicitConfirmedBindingProp = A2uiProperty.dynamicBoolean("explicitConfirmedBinding", required = true)
    private val statusBindingProp = A2uiProperty.dynamicString("statusBinding", required = true)
    private val agencyNoteProp = A2uiProperty.string("agencyNote", required = false)

    override val name: String = A2uiCatalogIds.V2.VISIT_REQUEST_FORM
    override val description: String = "Rich v2 visit form with visitMode, status binding, and explicit confirmation gate."
    override val properties: List<A2uiProperty<*>> = listOf(
        propertyIdProp,
        propertyTitleProp,
        availableDatesProp,
        dateBindingProp,
        timeSlotBindingProp,
        visitModeBindingProp,
        visitorNameBindingProp,
        visitorEmailBindingProp,
        notesBindingProp,
        explicitConfirmedBindingProp,
        statusBindingProp,
        agencyNoteProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[propertyIdProp] != null && !properties[availableDatesProp].isNullOrEmpty()

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val dates = properties[availableDatesProp].orEmpty()
        val selectedDate = properties.bind(dateBindingProp) ?: dates.firstOrNull().orEmpty()
        val rawSlot = properties.bind(timeSlotBindingProp) ?: VisitTimeSlot.MORNING.name
        val timeSlot = VisitTimeSlot.entries.firstOrNull { it.name == rawSlot } ?: VisitTimeSlot.MORNING
        val rawMode = properties.bind(visitModeBindingProp) ?: VisitMode.IN_PERSON.name
        val visitMode = VisitMode.entries.firstOrNull { it.name == rawMode } ?: VisitMode.IN_PERSON
        val visitorName = properties.bind(visitorNameBindingProp).orEmpty()
        val visitorEmail = properties.bind(visitorEmailBindingProp).orEmpty()
        val notes = properties.bind(notesBindingProp).orEmpty()
        val explicitConfirmed = properties.bind(explicitConfirmedBindingProp) ?: false
        val rawStatus = properties.bind(statusBindingProp) ?: VisitSubmissionStatus.IDLE.name
        val status = VisitSubmissionStatus.entries.firstOrNull { it.name == rawStatus } ?: VisitSubmissionStatus.IDLE

        val updateDate = properties.bindUpdater(dateBindingProp)
        val updateSlot = properties.bindUpdater(timeSlotBindingProp)
        val updateMode = properties.bindUpdater(visitModeBindingProp)
        val updateName = properties.bindUpdater(visitorNameBindingProp)
        val updateEmail = properties.bindUpdater(visitorEmailBindingProp)
        val updateNotes = properties.bindUpdater(notesBindingProp)
        val updateConfirmed = properties.bindUpdater(explicitConfirmedBindingProp)
        val updateStatus = properties.bindUpdater(statusBindingProp)

        VisitRequestFormV2(
            propertyId = properties[propertyIdProp].orEmpty(),
            propertyTitle = properties[propertyTitleProp].orEmpty(),
            availableDates = dates,
            selectedDate = selectedDate,
            selectedTimeSlot = timeSlot,
            selectedVisitMode = visitMode,
            visitorName = visitorName,
            visitorEmail = visitorEmail,
            notes = notes,
            explicitConfirmed = explicitConfirmed,
            status = status,
            agencyNote = properties[agencyNoteProp],
            onDateSelected = { next -> updateDate?.invoke(next) },
            onTimeSlotSelected = { slot -> updateSlot?.invoke(slot.name) },
            onVisitModeSelected = { mode -> updateMode?.invoke(mode.name) },
            onVisitorNameChanged = { next -> updateName?.invoke(next) },
            onVisitorEmailChanged = { next -> updateEmail?.invoke(next) },
            onNotesChanged = { next -> updateNotes?.invoke(next) },
            onExplicitConfirmedChanged = { next -> updateConfirmed?.invoke(next) },
            onConfirmedSubmit = { submission ->
                updateStatus?.invoke(VisitSubmissionStatus.SUBMITTING.name)
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.SUBMIT_VISIT,
                    context = submissionToActionMap(submission),
                )
            },
            modifier = modifier,
        )
    }
}
