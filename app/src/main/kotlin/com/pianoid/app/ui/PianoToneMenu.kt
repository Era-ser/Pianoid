package com.pianoid.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoid.app.audio.PianoTone

@Composable
internal fun PianoToneMenu(tone: PianoTone, onToneSelected: (PianoTone) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val accent = Color(0xFF93C5FD)
    val shape = RoundedCornerShape(10.dp)

    Box {
        Row(
            modifier = Modifier
                .height(48.dp)
                .semantics { stateDescription = tone.model }
                .clickable(role = Role.Button, onClickLabel = "选择钢琴音色") { expanded = true }
                .padding(vertical = 5.dp)
                .clip(shape)
                .background(PitchColors.ChipActiveBg)
                .border(1.dp, accent.copy(alpha = 0.55f), shape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text("音色", color = accent, fontSize = 12.sp, maxLines = 1)
            Text(tone.label, color = PitchColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("▾", modifier = Modifier.clearAndSetSemantics {}, color = accent, fontSize = 13.sp)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(258.dp),
            shape = RoundedCornerShape(14.dp),
            containerColor = PitchColors.TopBarBg,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, PitchColors.ChipBorder),
        ) {
            Text(
                text = "名琴风格 · 合成音色",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = PitchColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
            for (option in PianoTone.entries) {
                val current = option == tone
                DropdownMenuItem(
                    modifier = Modifier
                        .background(if (current) PitchColors.ChipActiveBg else Color.Transparent)
                        .semantics { selected = current },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${option.label} · ${option.model}",
                                color = if (current) accent else PitchColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                            )
                            Text(
                                text = option.description,
                                color = PitchColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    },
                    trailingIcon = {
                        if (current) {
                            Text("✓", modifier = Modifier.clearAndSetSemantics {}, color = accent)
                        }
                    },
                    onClick = {
                        expanded = false
                        onToneSelected(option)
                    },
                )
            }
        }
    }
}
