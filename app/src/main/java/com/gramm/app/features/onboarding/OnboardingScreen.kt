package com.gramm.app.features.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.data.local.entity.NutritionGoalsEntity
import com.gramm.app.data.local.entity.UserProfileEntity
import com.gramm.app.domain.calculator.NutritionCalculationInput
import com.gramm.app.domain.calculator.NutritionCalculator
import com.gramm.app.domain.model.*
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.presentation.components.GrammBrandLogo
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.motion.GrammMotion
import kotlin.math.roundToInt

private const val TOTAL_STEPS = 6

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfileEntity,
    currentLanguageTag: String = "ru",
    selectedIcon: AppIconVariant = AppIconVariant.GRAPHITE,
    onSelectLanguage: (String) -> Unit = {},
    onSaveDraft: (UserProfileEntity, Int) -> Unit,
    onPauseForLater: (UserProfileEntity, Int) -> Unit,
    onComplete: (UserProfileEntity, Boolean, NutritionGoalsEntity?) -> Unit
) {
    var step by remember { mutableIntStateOf(initialProfile.onboardingDraftStep.coerceIn(0, TOTAL_STEPS - 1)) }

    // Stage 1: Welcome & Goal
    var goalType by remember { mutableStateOf(initialProfile.goalType) }

    // Stage 2: Core Parameters
    var displayName by remember { mutableStateOf(initialProfile.displayName) }
    var sex by remember { mutableStateOf(initialProfile.sex) }
    var ageText by remember { mutableStateOf(initialProfile.ageYears.toString()) }
    var heightText by remember { mutableStateOf(initialProfile.heightCm.roundToInt().toString()) }
    var weightText by remember { mutableStateOf(initialProfile.currentWeightKg.toString()) }
    var targetWeightText by remember {
        mutableStateOf(
            if (initialProfile.goalType in setOf(NutritionGoalType.WEIGHT_LOSS, NutritionGoalType.MUSCLE_GAIN)) {
                initialProfile.targetWeightKg.toString()
            } else ""
        )
    }

    // Stage 3: Lifestyle & Activity (NEAT + Workouts separated)
    var occupationalActivity by remember { mutableStateOf(initialProfile.occupationalActivity) }
    var stepsText by remember { mutableStateOf(initialProfile.avgDailySteps?.toString().orEmpty()) }
    var workoutsPerWeek by remember { mutableIntStateOf(initialProfile.workoutsPerWeek) }
    var workoutDurationMin by remember { mutableIntStateOf(initialProfile.workoutDurationMinutes) }
    var selectedWorkoutTypes by remember {
        mutableStateOf(
            NutritionCalculator.parseWorkoutTypesCsv(initialProfile.workoutTypesCsv)
                .ifEmpty { setOf(WorkoutType.MIXED) }
        )
    }

    // Stage 4: Nutrition & Preferences (optional)
    var dietPreference by remember {
        mutableStateOf(
            runCatching {
                DietPreference.valueOf(initialProfile.dietaryPreferencesCsv.split(",").firstOrNull()?.trim().orEmpty())
            }.getOrDefault(DietPreference.BALANCED)
        )
    }
    var usualMeals by remember { mutableIntStateOf(initialProfile.usualMealsPerDay.coerceIn(2, 6)) }
    var macroPreference by remember {
        mutableStateOf(
            runCatching { MacroPreference.valueOf(initialProfile.macroPreference) }.getOrDefault(MacroPreference.BALANCED)
        )
    }
    var excludedFoodsText by remember { mutableStateOf(initialProfile.foodRestrictionsCsv) }
    var goalDisplayPref by remember {
        mutableStateOf(
            runCatching { GoalDisplayPreference.valueOf(initialProfile.goalDisplayPreference) }
                .getOrDefault(GoalDisplayPreference.CALORIES_AND_MACROS)
        )
    }

    // Stage 5: Safety & Limitations (optional, never stores diagnoses)
    var safetyFlags by remember {
        mutableStateOf(NutritionCalculator.parseSafetyFlagsCsv(initialProfile.safetyFlagsCsv))
    }

    // Stage 6: Manual override fields in confirmation screen
    var isEditingTargetsManually by remember { mutableStateOf(false) }
    var manualKcalText by remember { mutableStateOf("") }
    var manualProteinText by remember { mutableStateOf("") }
    var manualFatText by remember { mutableStateOf("") }
    var manualCarbsText by remember { mutableStateOf("") }

    // Validation
    val parsedAge = ageText.toIntOrNull()
    val parsedHeight = heightText.replace(',', '.').toDoubleOrNull()
    val parsedWeight = weightText.replace(',', '.').toDoubleOrNull()
    val parsedTargetWeight = targetWeightText.replace(',', '.').toDoubleOrNull()
    val parsedSteps = stepsText.toIntOrNull()?.takeIf { it in 500..40000 }

    val ageValid = parsedAge != null && parsedAge in 12..100
    val heightValid = parsedHeight != null && parsedHeight in 120.0..230.0
    val weightValid = parsedWeight != null && parsedWeight in 30.0..260.0
    val targetWeightValid = targetWeightText.isBlank() || (parsedTargetWeight != null && parsedTargetWeight in 30.0..260.0)
    val stage2Valid = ageValid && heightValid && weightValid && targetWeightValid

    fun buildProfileSnapshot(): UserProfileEntity {
        val safeAge = parsedAge?.coerceIn(12, 100) ?: 28
        val safeHeight = parsedHeight?.coerceIn(120.0, 230.0) ?: 170.0
        val safeWeight = parsedWeight?.coerceIn(30.0, 260.0) ?: 68.0
        val safeTarget = parsedTargetWeight?.coerceIn(30.0, 260.0) ?: safeWeight
        val effectiveFlags = safetyFlags.toMutableSet().apply {
            if (safeAge < 18) add(SafetyFlag.UNDER_18)
        }
        val legacyActivity = when {
            workoutsPerWeek >= 6 || occupationalActivity == OccupationalActivity.PHYSICAL_LABOR -> ActivityLevel.VERY_ACTIVE
            workoutsPerWeek >= 3 || occupationalActivity == OccupationalActivity.WALKING -> ActivityLevel.MODERATE
            workoutsPerWeek >= 1 || occupationalActivity == OccupationalActivity.STANDING -> ActivityLevel.LIGHT
            else -> ActivityLevel.SEDENTARY
        }
        return initialProfile.copy(
            id = 1,
            displayName = displayName.trim(),
            sex = sex,
            ageYears = safeAge,
            heightCm = safeHeight,
            currentWeightKg = safeWeight,
            targetWeightKg = safeTarget,
            activityLevel = legacyActivity,
            goalType = goalType,
            dietaryPreferencesCsv = dietPreference.name,
            foodRestrictionsCsv = excludedFoodsText.trim(),
            hasMedicalRestrictions = effectiveFlags.isNotEmpty(),
            occupationalActivity = occupationalActivity,
            avgDailySteps = parsedSteps,
            workoutsPerWeek = workoutsPerWeek,
            workoutDurationMinutes = workoutDurationMin,
            workoutTypesCsv = selectedWorkoutTypes.joinToString(",") { it.name },
            usualMealsPerDay = usualMeals,
            macroPreference = macroPreference.name,
            safetyFlagsCsv = effectiveFlags.joinToString(",") { it.name },
            goalDisplayPreference = goalDisplayPref.name,
            onboardingDraftStep = step
        )
    }

    val livePreviewResult = remember(
        goalType, sex, parsedAge, parsedHeight, parsedWeight,
        occupationalActivity, parsedSteps, workoutsPerWeek, workoutDurationMin,
        selectedWorkoutTypes, dietPreference, macroPreference, safetyFlags
    ) {
        val snap = buildProfileSnapshot()
        NutritionCalculator.calculate(
            NutritionCalculationInput(
                sex = snap.sex,
                ageYears = snap.ageYears,
                heightCm = snap.heightCm,
                weightKg = snap.currentWeightKg,
                activityLevel = snap.activityLevel,
                goalType = snap.goalType,
                occupationalActivity = snap.occupationalActivity,
                avgDailySteps = snap.avgDailySteps,
                workoutsPerWeek = snap.workoutsPerWeek,
                workoutDurationMinutes = snap.workoutDurationMinutes,
                workoutTypes = selectedWorkoutTypes,
                dietPreference = dietPreference,
                macroPreference = macroPreference,
                safetyFlags = NutritionCalculator.parseSafetyFlagsCsv(snap.safetyFlagsCsv),
                hasMedicalRestrictions = snap.hasMedicalRestrictions
            )
        )
    }

    LaunchedEffect(step, livePreviewResult) {
        if (step == TOTAL_STEPS - 1 && !isEditingTargetsManually) {
            manualKcalText = livePreviewResult.targetCalories.toString()
            manualProteinText = livePreviewResult.proteinGrams.toString()
            manualFatText = livePreviewResult.fatGrams.toString()
            manualCarbsText = livePreviewResult.carbsGrams.toString()
        }
    }

    val reducedMotion = GrammMotion.rememberReducedMotion()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (step > 0) {
                            IconButton(
                                onClick = {
                                    step -= 1
                                    onSaveDraft(buildProfileSnapshot(), step)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                            }
                        } else {
                            GrammBrandLogo(size = 32.dp, selectedIcon = selectedIcon)
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step_counter, step + 1, TOTAL_STEPS),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("ru" to "RU", "en" to "EN").forEach { (tag, label) ->
                            val selected = currentLanguageTag.equals(tag, ignoreCase = true)
                            Surface(
                                onClick = { onSelectLanguage(tag) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                )
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = { onPauseForLater(buildProfileSnapshot(), step) }
                    ) {
                        Text(stringResource(R.string.onboarding_resume_later))
                    }
                }

                // 6-segment architectural progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(TOTAL_STEPS) { idx ->
                        val active = idx <= step
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                )
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step == 3 || step == 4) {
                        OutlinedButton(
                            onClick = {
                                step += 1
                                onSaveDraft(buildProfileSnapshot(), step)
                            },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text(stringResource(R.string.onboarding_skip_step))
                        }
                    }

                    if (step < TOTAL_STEPS - 1) {
                        val canContinue = when (step) {
                            1 -> stage2Valid
                            else -> true
                        }
                        Button(
                            onClick = {
                                step += 1
                                onSaveDraft(buildProfileSnapshot(), step)
                            },
                            enabled = canContinue,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.action_next), fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = {
                                val finalProfile = buildProfileSnapshot()
                                val customGoals = if (isEditingTargetsManually) {
                                    val k = manualKcalText.toIntOrNull()?.coerceIn(1000, 6500) ?: livePreviewResult.targetCalories
                                    val p = manualProteinText.toIntOrNull()?.coerceIn(20, 450) ?: livePreviewResult.proteinGrams
                                    val f = manualFatText.toIntOrNull()?.coerceIn(15, 250) ?: livePreviewResult.fatGrams
                                    val c = manualCarbsText.toIntOrNull()?.coerceIn(0, 900) ?: livePreviewResult.carbsGrams
                                    NutritionGoalsEntity(
                                        id = 1,
                                        bmrKcal = livePreviewResult.bmrKcal,
                                        bmrRangeMinKcal = livePreviewResult.bmrRangeMinKcal,
                                        bmrRangeMaxKcal = livePreviewResult.bmrRangeMaxKcal,
                                        tdeeKcal = livePreviewResult.tdeeKcal,
                                        targetCalories = k,
                                        proteinGrams = p,
                                        fatGrams = f,
                                        carbsGrams = c,
                                        fiberGrams = livePreviewResult.fiberGrams,
                                        waterGoalMl = livePreviewResult.waterGoalMl,
                                        isManualOverride = true,
                                        safetyAutoTargetDisabled = livePreviewResult.safetyAutoTargetDisabled,
                                        formulaSummary = livePreviewResult.formulaSummary
                                    )
                                } else null
                                onComplete(finalProfile, true, customGoals)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.onboarding_confirm_and_start), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = step,
            transitionSpec = { GrammMotion.cardEnter(reducedMotion) togetherWith GrammMotion.cardExit(reducedMotion) },
            label = "onboarding_step",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentStep) {
                    // ==================== STAGE 1: WELCOME & GOAL ====================
                    0 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage1_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage1_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))

                        val goalsList = listOf(
                            Triple(NutritionGoalType.WEIGHT_LOSS, R.string.goal_weight_loss, R.string.goal_weight_loss_desc),
                            Triple(NutritionGoalType.MAINTENANCE, R.string.goal_maintenance, R.string.goal_maintenance_desc),
                            Triple(NutritionGoalType.MUSCLE_GAIN, R.string.goal_muscle_gain, R.string.goal_muscle_gain_desc),
                            Triple(NutritionGoalType.RECOMPOSITION, R.string.goal_recomposition, R.string.goal_recomposition_desc),
                            Triple(NutritionGoalType.HABIT_IMPROVEMENT, R.string.goal_habits, R.string.goal_habits_desc),
                            Triple(NutritionGoalType.NUTRITION_CONTROL, R.string.goal_nutrition_control, R.string.goal_nutrition_control_desc)
                        )
                        goalsList.forEach { (type, titleRes, descRes) ->
                            SelectableOptionCard(
                                title = stringResource(titleRes),
                                subtitle = stringResource(descRes),
                                selected = goalType == type,
                                icon = when (type) {
                                    NutritionGoalType.WEIGHT_LOSS -> Icons.Rounded.TrendingDown
                                    NutritionGoalType.MAINTENANCE -> Icons.Rounded.Balance
                                    NutritionGoalType.MUSCLE_GAIN -> Icons.Rounded.FitnessCenter
                                    NutritionGoalType.RECOMPOSITION -> Icons.Rounded.AutoGraph
                                    NutritionGoalType.HABIT_IMPROVEMENT -> Icons.Rounded.Spa
                                    else -> Icons.Rounded.Insights
                                },
                                onClick = { goalType = type }
                            )
                        }
                    }

                    // ==================== STAGE 2: CORE PARAMETERS ====================
                    1 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage2_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage2_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text(stringResource(R.string.field_name_optional)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        GrammSurfaceCard {
                            Text(
                                text = stringResource(R.string.field_sex_formula_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.field_sex_formula_explain),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    BiologicalSex.FEMALE to R.string.sex_female,
                                    BiologicalSex.MALE to R.string.sex_male,
                                    BiologicalSex.OTHER to R.string.sex_prefer_not_to_say
                                ).forEach { (s, labelRes) ->
                                    FilterChip(
                                        selected = sex == s,
                                        onClick = { sex = s },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                            if (sex == BiologicalSex.OTHER) {
                                Text(
                                    text = stringResource(R.string.sex_prefer_not_to_say_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { ageText = it.filter(Char::isDigit).take(3) },
                                label = { Text(stringResource(R.string.field_age)) },
                                isError = ageText.isNotEmpty() && !ageValid,
                                supportingText = if (ageText.isNotEmpty() && !ageValid) {
                                    { Text("12–100") }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                                label = { Text(stringResource(R.string.field_height_cm)) },
                                isError = heightText.isNotEmpty() && !heightValid,
                                supportingText = if (heightText.isNotEmpty() && !heightValid) {
                                    { Text("120–230") }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = weightText,
                                onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                                label = { Text(stringResource(R.string.field_current_weight_kg)) },
                                isError = weightText.isNotEmpty() && !weightValid,
                                supportingText = if (weightText.isNotEmpty() && !weightValid) {
                                    { Text("30–260") }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = targetWeightText,
                                onValueChange = { targetWeightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                                label = { Text(stringResource(R.string.field_target_weight_optional)) },
                                isError = !targetWeightValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // ==================== STAGE 3: LIFESTYLE & ACTIVITY ====================
                    2 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage3_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage3_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = stringResource(R.string.onboarding_neat_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        listOf(
                            Triple(OccupationalActivity.SEDENTARY, R.string.occ_sedentary, R.string.occ_sedentary_desc),
                            Triple(OccupationalActivity.STANDING, R.string.occ_standing, R.string.occ_standing_desc),
                            Triple(OccupationalActivity.WALKING, R.string.occ_walking, R.string.occ_walking_desc),
                            Triple(OccupationalActivity.PHYSICAL_LABOR, R.string.occ_physical, R.string.occ_physical_desc)
                        ).forEach { (occ, titleRes, descRes) ->
                            SelectableOptionCard(
                                title = stringResource(titleRes),
                                subtitle = stringResource(descRes),
                                selected = occupationalActivity == occ,
                                onClick = { occupationalActivity = occ }
                            )
                        }

                        OutlinedTextField(
                            value = stepsText,
                            onValueChange = { stepsText = it.filter(Char::isDigit).take(5) },
                            label = { Text(stringResource(R.string.onboarding_steps_optional)) },
                            placeholder = { Text("7500") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        GrammSurfaceCard {
                            Text(
                                text = stringResource(R.string.onboarding_workouts_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.onboarding_workouts_per_week, workoutsPerWeek),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = workoutsPerWeek.toFloat(),
                                onValueChange = { workoutsPerWeek = it.roundToInt() },
                                valueRange = 0f..7f,
                                steps = 6
                            )
                            if (workoutsPerWeek > 0) {
                                Text(
                                    text = stringResource(R.string.onboarding_workout_duration, workoutDurationMin),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Slider(
                                    value = workoutDurationMin.toFloat(),
                                    onValueChange = { workoutDurationMin = (it / 5f).roundToInt() * 5 },
                                    valueRange = 15f..120f,
                                    steps = 20
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_workout_types_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        WorkoutType.STRENGTH to R.string.workout_strength,
                                        WorkoutType.CARDIO to R.string.workout_cardio,
                                        WorkoutType.RUNNING to R.string.workout_running,
                                        WorkoutType.SWIMMING to R.string.workout_swimming,
                                        WorkoutType.TEAM_SPORTS to R.string.workout_team_sports,
                                        WorkoutType.MIXED to R.string.workout_mixed,
                                        WorkoutType.OTHER to R.string.workout_other
                                    ).forEach { (wt, labelRes) ->
                                        val isSel = wt in selectedWorkoutTypes
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                selectedWorkoutTypes = if (isSel && selectedWorkoutTypes.size > 1) {
                                                    selectedWorkoutTypes - wt
                                                } else {
                                                    selectedWorkoutTypes + wt
                                                }
                                            },
                                            label = { Text(stringResource(labelRes)) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ==================== STAGE 4: NUTRITION & PREFERENCES ====================
                    3 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage4_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage4_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        GrammSurfaceCard {
                            Text(stringResource(R.string.onboarding_diet_type), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    DietPreference.BALANCED to R.string.diet_balanced,
                                    DietPreference.HIGH_PROTEIN to R.string.diet_high_protein,
                                    DietPreference.LOW_CARB to R.string.diet_low_carb,
                                    DietPreference.MEDITERRANEAN to R.string.diet_mediterranean,
                                    DietPreference.VEGETARIAN to R.string.diet_vegetarian,
                                    DietPreference.VEGAN to R.string.diet_vegan,
                                    DietPreference.CUSTOM to R.string.diet_custom
                                ).forEach { (pref, labelRes) ->
                                    FilterChip(
                                        selected = dietPreference == pref,
                                        onClick = { dietPreference = pref },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                        }

                        GrammSurfaceCard {
                            Text(
                                text = stringResource(R.string.onboarding_usual_meals, usualMeals),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = usualMeals.toFloat(),
                                onValueChange = { usualMeals = it.roundToInt() },
                                valueRange = 2f..6f,
                                steps = 3
                            )

                            Text(stringResource(R.string.onboarding_macro_pref), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    MacroPreference.BALANCED to R.string.macro_pref_balanced,
                                    MacroPreference.HIGHER_PROTEIN to R.string.macro_pref_higher_protein,
                                    MacroPreference.HIGHER_CARB to R.string.macro_pref_higher_carb,
                                    MacroPreference.HIGHER_FAT to R.string.macro_pref_higher_fat
                                ).forEach { (mp, labelRes) ->
                                    FilterChip(
                                        selected = macroPreference == mp,
                                        onClick = { macroPreference = mp },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = excludedFoodsText,
                            onValueChange = { excludedFoodsText = it },
                            label = { Text(stringResource(R.string.onboarding_excluded_foods)) },
                            placeholder = { Text(stringResource(R.string.onboarding_excluded_foods_hint)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // ==================== STAGE 5: SAFETY & LIMITATIONS ====================
                    4 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage5_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage5_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        listOf(
                            SafetyFlag.UNDER_18 to R.string.safety_under_18,
                            SafetyFlag.PREGNANCY_OR_LACTATION to R.string.safety_pregnancy,
                            SafetyFlag.THERAPEUTIC_DIET to R.string.safety_therapeutic_diet,
                            SafetyFlag.ENERGY_AFFECTING_CONDITION to R.string.safety_energy_condition,
                            SafetyFlag.RESTRICTION_UNSAFE to R.string.safety_restriction_unsafe
                        ).forEach { (flag, labelRes) ->
                            val checked = flag in safetyFlags || (flag == SafetyFlag.UNDER_18 && (parsedAge ?: 28) < 18)
                            GrammSurfaceCard(
                                modifier = Modifier.clickable {
                                    safetyFlags = if (flag in safetyFlags) safetyFlags - flag else safetyFlags + flag
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            safetyFlags = if (isChecked) safetyFlags + flag else safetyFlags - flag
                                        }
                                    )
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = safetyFlags.isNotEmpty() || (parsedAge ?: 28) < 18) {
                            GrammSurfaceCard {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = stringResource(R.string.safety_auto_target_disabled_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // ==================== STAGE 6: PERSONALIZED SUMMARY & CONFIRMATION ====================
                    5 -> {
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage6_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.onboarding_v5_stage6_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (livePreviewResult.safetyAutoTargetDisabled) {
                            GrammSurfaceCard {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = stringResource(R.string.safety_summary_manual_banner),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        // Energy breakdown card (BMR, TDEE, Target)
                        GrammSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.onboarding_target_calories_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${livePreviewResult.targetCalories} ${stringResource(R.string.unit_kcal)}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TextButton(onClick = { isEditingTargetsManually = !isEditingTargetsManually }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.onboarding_edit_targets))
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            val bmrText = if (livePreviewResult.isSexRangeEstimate && livePreviewResult.bmrRangeMinKcal != null && livePreviewResult.bmrRangeMaxKcal != null) {
                                "${livePreviewResult.bmrRangeMinKcal}–${livePreviewResult.bmrRangeMaxKcal} (${livePreviewResult.bmrKcal})"
                            } else {
                                "${livePreviewResult.bmrKcal}"
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MetricMiniPill(label = "BMR", value = "$bmrText ${stringResource(R.string.unit_kcal)}")
                                MetricMiniPill(label = "TDEE", value = "${livePreviewResult.tdeeKcal} ${stringResource(R.string.unit_kcal)}")
                                MetricMiniPill(label = stringResource(R.string.label_exercise_short), value = "+${livePreviewResult.dailyExerciseKcal}")
                            }

                            Spacer(Modifier.height(8.dp))
                            // Macros breakdown
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MacroSummaryCol(stringResource(R.string.macro_protein), livePreviewResult.proteinGrams, livePreviewResult.proteinPct)
                                MacroSummaryCol(stringResource(R.string.macro_fat), livePreviewResult.fatGrams, livePreviewResult.fatPct)
                                MacroSummaryCol(stringResource(R.string.macro_carbs), livePreviewResult.carbsGrams, livePreviewResult.carbsPct)
                            }
                            LinearProgressIndicator(
                                progress = { 1f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(
                                    R.string.onboarding_macro_reconcile_note,
                                    livePreviewResult.reconciledCalories,
                                    "%.2f".format(livePreviewResult.proteinGramsPerKgRef)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (livePreviewResult.usedAdjustedWeightForProtein) {
                                Text(
                                    text = stringResource(R.string.onboarding_adjusted_weight_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Optional manual edit inputs
                        AnimatedVisibility(visible = isEditingTargetsManually) {
                            GrammSurfaceCard {
                                Text(
                                    text = stringResource(R.string.onboarding_manual_override_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedTextField(
                                    value = manualKcalText,
                                    onValueChange = { manualKcalText = it.filter(Char::isDigit).take(4) },
                                    label = { Text(stringResource(R.string.field_target_calories)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = manualProteinText,
                                        onValueChange = { manualProteinText = it.filter(Char::isDigit).take(3) },
                                        label = { Text(stringResource(R.string.macro_protein_short)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = manualFatText,
                                        onValueChange = { manualFatText = it.filter(Char::isDigit).take(3) },
                                        label = { Text(stringResource(R.string.macro_fat_short)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = manualCarbsText,
                                        onValueChange = { manualCarbsText = it.filter(Char::isDigit).take(3) },
                                        label = { Text(stringResource(R.string.macro_carbs_short)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Explanation + quick-jump edit buttons
                        GrammSurfaceCard {
                            Text(
                                text = stringResource(R.string.calc_method_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.calc_method_brief_explain),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.onboarding_jump_edit_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    0 to R.string.onboarding_jump_goal,
                                    1 to R.string.onboarding_jump_params,
                                    2 to R.string.onboarding_jump_activity,
                                    3 to R.string.onboarding_jump_prefs,
                                    4 to R.string.onboarding_jump_safety
                                ).forEach { (idx, labelRes) ->
                                    AssistChip(
                                        onClick = { step = idx },
                                        label = { Text(stringResource(labelRes)) }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MacroSummaryCol(label: String, grams: Int, pct: Int) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = "${grams}г ($pct%)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
