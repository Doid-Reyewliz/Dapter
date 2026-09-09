package com.example.presentation.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HeaderTypographyConfig
import com.example.ui.theme.M3ArchShape
import com.example.ui.theme.M3ExpressiveShapeRegistry
import com.example.ui.theme.M3FontFamilyChoice
import com.example.ui.theme.M3MorphingShape
import com.example.ui.theme.M3ScallopedShape
import com.example.ui.theme.M3ShapeToken
import com.example.ui.theme.M3SlantedShape
import com.example.ui.theme.M3TensionShape
import com.example.ui.theme.createHeaderTextStyle
import com.example.ui.theme.createRoundedNumberTextStyle
import kotlin.math.roundToInt

/**
 * Material 3 Expressive Shape & Typography Studio Dialog
 *
 * Implements M3 Expressive principles:
 * 1) Use shapes and text in harmony (echoing attributes of typography)
 * 2) Morph shapes to connect function and feeling (interaction states, progress)
 * 3) Be bold and dare to embrace tension (contrasting sharp and rounded shapes)
 * 4) Deep Typography customization: Display, Headline, Title, Body, Label
 * 5) Color roles adherence: Surface Container, Primary, Secondary, Tertiary
 */
@Composable
fun HeaderTypographyDialog(
    currentConfig: HeaderTypographyConfig,
    userName: String,
    onDismiss: () -> Unit,
    onSaveConfig: (HeaderTypographyConfig) -> Unit,
    onResetDefaults: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Typography, 1 = Shapes & Morphing, 2 = Harmony Presets

    // Typography State
    var fontChoice by remember { mutableStateOf(currentConfig.fontChoice) }
    var weight by remember { mutableIntStateOf(currentConfig.weight) }
    var widthScale by remember { mutableFloatStateOf(currentConfig.widthScale) }
    var descenderDepth by remember { mutableFloatStateOf(currentConfig.descenderDepth) }
    var fontSizeSp by remember { mutableFloatStateOf(currentConfig.fontSizeSp) }
    var lineHeightRatio by remember { mutableFloatStateOf(currentConfig.lineHeightRatio) }
    var isItalic by remember { mutableStateOf(currentConfig.isItalic) }
    var isUppercase by remember { mutableStateOf(currentConfig.isUppercase) }
    var letterSpacingSp by remember { mutableFloatStateOf(currentConfig.letterSpacingSp) }
    var shapeToken by remember { mutableStateOf(currentConfig.shapeToken) }
    var selectedPresetName by remember { mutableStateOf(currentConfig.presetName) }

    // Shape Morphing Interactive Playground State
    var morphProgress by remember { mutableFloatStateOf(0f) }
    var isMorphToggled by remember { mutableStateOf(false) }

    val animatedMorph by animateFloatAsState(
        targetValue = if (isMorphToggled) 1f else morphProgress,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "shape_morph"
    )

    val activeConfig = HeaderTypographyConfig(
        weight = weight,
        widthScale = widthScale,
        descenderDepth = descenderDepth,
        fontSizeSp = fontSizeSp,
        lineHeightRatio = lineHeightRatio,
        presetName = selectedPresetName,
        fontChoice = fontChoice,
        isItalic = isItalic,
        isUppercase = isUppercase,
        letterSpacingSp = letterSpacingSp,
        shapeToken = shapeToken
    )

    val currentShapeTokenEnum = try {
        M3ShapeToken.valueOf(shapeToken)
    } catch (e: Exception) {
        M3ShapeToken.COOKIE_8
    }

    val activeShape = remember(currentShapeTokenEnum) {
        M3ExpressiveShapeRegistry.getShape(currentShapeTokenEnum)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.FormatShapes,
                        contentDescription = "M3 Expressive",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Shape & Type Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                OutlinedButton(
                    onClick = {
                        val def = HeaderTypographyConfig()
                        weight = def.weight
                        widthScale = def.widthScale
                        descenderDepth = def.descenderDepth
                        fontSizeSp = def.fontSizeSp
                        lineHeightRatio = def.lineHeightRatio
                        selectedPresetName = def.presetName
                        fontChoice = def.fontChoice
                        isItalic = def.isItalic
                        isUppercase = def.isUppercase
                        letterSpacingSp = def.letterSpacingSp
                        shapeToken = def.shapeToken
                        onResetDefaults()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset",
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tabs: Typography, Shapes & Morph, Harmony
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Typography") },
                        icon = { Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Shapes & Morph") },
                        icon = { Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("M3 Presets") },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                // -------------------------------------------------------------
                // TAB 0: TYPOGRAPHY & TYPE SCALE
                // -------------------------------------------------------------
                if (selectedTab == 0) {
                    // Live Header Preview framed in the active M3 Shape
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = activeShape,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "DISPLAY PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val displayText = if (isUppercase) "GOOD MORNING, ${userName.uppercase()}" else "Good morning, $userName"
                            Text(
                                text = displayText,
                                style = createHeaderTextStyle(activeConfig),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            // Display Numerals Preview
                            Text(
                                text = "₸ 1,245,800.00",
                                style = createHeaderTextStyle(
                                    activeConfig.copy(
                                        fontSizeSp = (fontSizeSp * 1.08f),
                                        weight = (weight + 80).coerceAtMost(1000)
                                    )
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Font Family Selection
                    Column {
                        Text(
                            text = "FONT FAMILY / EXPRESSION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            M3FontFamilyChoice.values().forEach { familyChoice ->
                                val isSelected = fontChoice == familyChoice.name
                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        if (isSelected) 2.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            fontChoice = familyChoice.name
                                            if (familyChoice == M3FontFamilyChoice.SERAFINA_SERIF) {
                                                isItalic = true
                                                shapeToken = M3ShapeToken.PUFFY.name
                                            } else if (familyChoice == M3FontFamilyChoice.CONDENSED_PUNCH) {
                                                isUppercase = true
                                                shapeToken = M3ShapeToken.TENSION_ASYMMETRIC.name
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = familyChoice.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = familyChoice.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { fontChoice = familyChoice.name },
                                            label = { Text(if (isSelected) "Active" else "Select") },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Toggles: Italic & Uppercase
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
                            label = { Text("Italic (Expressive)", fontStyle = FontStyle.Italic) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isUppercase,
                            onClick = { isUppercase = !isUppercase },
                            label = { Text("UPPERCASE") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 1. Weight Axis Control (100 - 1000)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Weight (wght)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "$weight",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = weight.toFloat(),
                            onValueChange = { weight = it.roundToInt() },
                            valueRange = 200f..950f,
                            steps = 14,
                            modifier = Modifier.fillMaxWidth().testTag("header_weight_slider")
                        )
                    }

                    // 2. Width Axis Control (wdth: 0.80x to 1.35x)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Width Scaling (wdth)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${(widthScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = widthScale,
                            onValueChange = { widthScale = it },
                            valueRange = 0.80f..1.35f,
                            modifier = Modifier.fillMaxWidth().testTag("header_width_slider")
                        )
                    }

                    // 3. Letter Spacing (Tracking)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tracking / Letter Spacing",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${"%.2f".format(letterSpacingSp)} sp",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = letterSpacingSp,
                            onValueChange = { letterSpacingSp = it },
                            valueRange = -1.5f..2.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // 4. Height & Size
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Font Size & Optical Scale",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${fontSizeSp.roundToInt()}sp",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = fontSizeSp,
                            onValueChange = { fontSizeSp = it },
                            valueRange = 18f..38f,
                            steps = 19,
                            modifier = Modifier.fillMaxWidth().testTag("header_size_slider")
                        )
                    }
                }

                // -------------------------------------------------------------
                // TAB 1: SHAPES & MORPHING STUDIO
                // -------------------------------------------------------------
                if (selectedTab == 1) {
                    // Shape Morphing Interactive Playground
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "SHAPE MORPHING PLAYGROUND",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Shapes morph to connect function and feeling on interaction states (tap, select, progress).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Interactive Morphing Box
                            val morphingShape = remember(animatedMorph) {
                                M3MorphingShape(
                                    progress = animatedMorph,
                                    startRadiusDp = 50.dp,
                                    endRadiusDp = 10.dp,
                                    endSharpCut = true
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(morphingShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable {
                                        isMorphToggled = !isMorphToggled
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Morph",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isMorphToggled) "Morphed!" else "Tap to Morph",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Morph Progress: ${(animatedMorph * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Slider(
                                value = morphProgress,
                                onValueChange = {
                                    isMorphToggled = false
                                    morphProgress = it
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Shape Catalog Selection
                    Column {
                        Text(
                            text = "M3 EXPRESSIVE SHAPE CATALOG",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Select an expressive shape to pair with your typography and containers:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Grid of shapes from M3 Shape Catalog
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            M3ShapeToken.values().forEach { token ->
                                val isSelected = shapeToken == token.name
                                val tokenShape = remember(token) { M3ExpressiveShapeRegistry.getShape(token) }

                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(
                                        if (isSelected) 2.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            shapeToken = token.name
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        // Shape Silhouette Preview
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(tokenShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.secondary
                                                    else MaterialTheme.colorScheme.primaryContainer
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "M3",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = if (isSelected) MaterialTheme.colorScheme.onSecondary
                                                else MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = token.label,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${token.category} • ${token.description}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { shapeToken = token.name },
                                            label = { Text(if (isSelected) "Active" else "Apply") },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // TAB 2: HARMONY PRESETS (SHAPE + TEXT IN HARMONY)
                // -------------------------------------------------------------
                if (selectedTab == 2) {
                    Column {
                        Text(
                            text = "SHAPE & TYPE HARMONY PRESETS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Curated pairs where expressive shapes echo the visual attributes of typography.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        HeaderTypographyConfig.ALL_PRESETS.forEach { preset ->
                            val isSelected = selectedPresetName == preset.presetName
                            val presetShapeToken = try {
                                M3ShapeToken.valueOf(preset.shapeToken)
                            } catch (e: Exception) {
                                M3ShapeToken.COOKIE_8
                            }
                            val pShape = remember(presetShapeToken) { M3ExpressiveShapeRegistry.getShape(presetShapeToken) }

                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    if (isSelected) 2.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        weight = preset.weight
                                        widthScale = preset.widthScale
                                        descenderDepth = preset.descenderDepth
                                        fontSizeSp = preset.fontSizeSp
                                        lineHeightRatio = preset.lineHeightRatio
                                        selectedPresetName = preset.presetName
                                        fontChoice = preset.fontChoice
                                        isItalic = preset.isItalic
                                        isUppercase = preset.isUppercase
                                        letterSpacingSp = preset.letterSpacingSp
                                        shapeToken = preset.shapeToken
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Shape Silhouette
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(pShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.tertiary
                                                else MaterialTheme.colorScheme.tertiaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.presetName.take(2).uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.presetName,
                                            style = createHeaderTextStyle(preset.copy(fontSizeSp = 20f)),
                                            color = if (isSelected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Font: ${preset.fontChoice} • Shape: ${preset.shapeToken}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            weight = preset.weight
                                            widthScale = preset.widthScale
                                            descenderDepth = preset.descenderDepth
                                            fontSizeSp = preset.fontSizeSp
                                            lineHeightRatio = preset.lineHeightRatio
                                            selectedPresetName = preset.presetName
                                            fontChoice = preset.fontChoice
                                            isItalic = preset.isItalic
                                            isUppercase = preset.isUppercase
                                            letterSpacingSp = preset.letterSpacingSp
                                            shapeToken = preset.shapeToken
                                        },
                                        label = { Text(if (isSelected) "Active" else "Apply") },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveConfig(activeConfig)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("save_header_typography_btn")
            ) {
                Text("Apply & Save")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

