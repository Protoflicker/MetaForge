package com.example.metaforge.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** All heroes or those of a lane. The draft and the hero list use the same row. */
@Composable
fun LaneChips(chosen: Set<HeroLane>, onLane: (HeroLane?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        ChoicePlate(chosen.isEmpty(), { onLane(null) }, Modifier.weight(0.8f).heightIn(min = 50.dp).semantics { contentDescription = "All lanes" }) { ink ->
            Text("All", style = MFType.strong(15.sp.capped()), color = ink, maxLines = 1)
        }
        HeroLane.InDraft.forEach { lane ->
            ChoicePlate(lane in chosen, { onLane(lane) }, Modifier.weight(1f).heightIn(min = 50.dp)) { ink ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LaneGlyph(lane, ink, size = 19.dp)
                    Text(lane.shortName, style = MFType.strong(13.sp.capped()), color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
