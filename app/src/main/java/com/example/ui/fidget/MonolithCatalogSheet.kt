package com.example.ui.fidget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * 6 Physical Mechanical Taxonomy Families classifying all 42 Zar 3D Monolith mechanisms.
 */
enum class MechTaxonomyCategory(val shortLabel: String, val title: String) {
    SPRINGS("YAYLAR", "Yaylar & Kinetik"),
    LEVERS("KOLLAR", "Kollar & Sürgüler"),
    SWITCHES("ŞALTER", "Şalter & Tuşlar"),
    DIALS("DİYAL", "Diyal & Çarklar"),
    SENSORS("SENSÖR", "Sensör & Fizik"),
    PUZZLES("ZEKA", "Oyun & Zeka")
}

data class CatalogMechEntry(
    val bank: MonolithBank,
    val face: MonolithFace,
    val category: MechTaxonomyCategory,
    val mechTag: String
)

/**
 * Complete classified catalog of all 42 interactive 3D mechanisms (7 banks × 6 faces).
 */
val MONOLITH_MECHANICAL_CATALOG: List<CatalogMechEntry> = listOf(
    // ---- YAYLAR & KİNETİK (Springs & Stored Energy) ----
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.SARKAC, MechTaxonomyCategory.SPRINGS, "Sarmal · Belleville · Spiral"),
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.KLIK, MechTaxonomyCategory.SPRINGS, "J-Yuva Bolt-Action Yay"),
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.KLIK, MechTaxonomyCategory.SPRINGS, "Sarmal Pinbol Fırlatıcı"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.SARKAC, MechTaxonomyCategory.SPRINGS, "Denge Sarkacı & Eşapman"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.KLIK, MechTaxonomyCategory.SPRINGS, "Newton Kinetik Beşiği"),

    // ---- KOLLAR & SÜRGÜLER (Levers, Latches & Sliders) ----
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.SALTER, MechTaxonomyCategory.LEVERS, "5-Durak Jet Gaz Kolu"),
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.BULUB, MechTaxonomyCategory.LEVERS, "Çift Çelik Kasa Sürgüsü"),
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.CARK, MechTaxonomyCategory.LEVERS, "Yaylı Menteşe & Çakmak"),
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.SARKAC, MechTaxonomyCategory.LEVERS, "6-Mıknatıslı Titanyum EDC"),
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.SALTER, MechTaxonomyCategory.LEVERS, "Leica Film Kolu & İris"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.SARKAC, MechTaxonomyCategory.LEVERS, "25-Boncuklu Braun Abaküs"),

    // ---- ŞALTER & TUŞLAR (Switches, Guards & Mechanical Keys) ----
    CatalogMechEntry(MonolithBank.BANK_F, MonolithFace.VOLAN, MechTaxonomyCategory.SWITCHES, "3x Kokpit Füze Şalteri"),
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.VOLAN, MechTaxonomyCategory.SWITCHES, "4 Tip Mekanik Switch"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.SALTER, MechTaxonomyCategory.SWITCHES, "4x Şalter & Stüdyo Fader"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.KLIK, MechTaxonomyCategory.SWITCHES, "ET66 Tuşlar & Sayaç"),
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.KLIK, MechTaxonomyCategory.SWITCHES, "Sonsuz Pop-It Matrisi"),
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.SALTER, MechTaxonomyCategory.SWITCHES, "Çift Makara Kaset Deck"),
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.BULUB, MechTaxonomyCategory.SWITCHES, "7-Tuş Pentatonik Synth"),

    // ---- DİYAL & ÇARKLAR (Dials, Bezels, Gears & Ratchets) ----
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.BULUB, MechTaxonomyCategory.DIALS, "60-Tık Tek Yönlü Bezel"),
    CatalogMechEntry(MonolithBank.BANK_G, MonolithFace.CARK, MechTaxonomyCategory.DIALS, "Yaylı Telefon Kadranı"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.VOLAN, MechTaxonomyCategory.DIALS, "36-Dişli Ağır Volan"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.CARK, MechTaxonomyCategory.DIALS, "16:10 İkiz Dişli & Mandal"),
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.CARK, MechTaxonomyCategory.DIALS, "İsviçre Şifreli Kasa"),
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.SALTER, MechTaxonomyCategory.DIALS, "Otomatik Saat Rotoru"),

    // ---- SENSÖR & FİZİK (Hardware Sensors & Analog Physics) ----
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.VOLAN, MechTaxonomyCategory.SENSORS, "Jiroskop Su Terazisi"),
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.KLIK, MechTaxonomyCategory.SENSORS, "Eğimli Çelik Labirent"),
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.BULUB, MechTaxonomyCategory.SENSORS, "12-Damla Sıvı Cıva"),
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.CARK, MechTaxonomyCategory.SENSORS, "Manyetometre Pusula"),
    CatalogMechEntry(MonolithBank.BANK_E, MonolithFace.SARKAC, MechTaxonomyCategory.SENSORS, "3-Eksen Sismograf"),
    CatalogMechEntry(MonolithBank.BANK_A, MonolithFace.BULUB, MechTaxonomyCategory.SENSORS, "Manyetik Çelik Bilyeler"),
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.SARKAC, MechTaxonomyCategory.SENSORS, "5×5 Manyetik Pusula Ağı"),

    // ---- OYUN & ZEKA (Cerebral Puzzles & Flow Instruments) ----
    CatalogMechEntry(MonolithBank.BANK_B, MonolithFace.VOLAN, MechTaxonomyCategory.PUZZLES, "Salla-At Çift Braun Zar"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.VOLAN, MechTaxonomyCategory.PUZZLES, "4×4 Ritim Sıralayıcı"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.SALTER, MechTaxonomyCategory.PUZZLES, "Lissajous Osiloskop"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.KLIK, MechTaxonomyCategory.PUZZLES, "1-8 Kaydırmalı Bulmaca"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.BULUB, MechTaxonomyCategory.PUZZLES, "Simon Hafıza Sekansı"),
    CatalogMechEntry(MonolithBank.BANK_C, MonolithFace.CARK, MechTaxonomyCategory.PUZZLES, "Conway Yaşam Oyunu"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.VOLAN, MechTaxonomyCategory.PUZZLES, "4×4 Işıkları Söndür"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.SALTER, MechTaxonomyCategory.PUZZLES, "4-Disk Hanoi Kuleleri"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.BULUB, MechTaxonomyCategory.PUZZLES, "4-Renk Mastermind"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.CARK, MechTaxonomyCategory.PUZZLES, "Elektrik Devre Rotası"),
    CatalogMechEntry(MonolithBank.BANK_D, MonolithFace.SARKAC, MechTaxonomyCategory.PUZZLES, "Armonik Gezegen Yörüngesi")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonolithCatalogSheet(
    activeBank: MonolithBank,
    activeFace: MonolithFace,
    signalOrange: Color,
    isDark: Boolean,
    onSelectMechanism: (MonolithBank, MonolithFace) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf<MechTaxonomyCategory?>(null) }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) MONOLITH_MECHANICAL_CATALOG
        else MONOLITH_MECHANICAL_CATALOG.filter { it.category == selectedCategory }
    }

    val containerBg = if (isDark) Color(0xFF16181D) else Color(0xFFF6F4EE)
    val cardBg = if (isDark) Color(0xFF20232A) else Color(0xFFFFFFFF)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = containerBg,
        modifier = Modifier.testTag("fidget_catalog_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ZAR MEKANİK ATLAS · ${MONOLITH_MECHANICAL_CATALOG.size}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "6 fiziksel kategori · Tek dokunuşla yüzeye atla",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("fidget_catalog_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kataloğu kapat",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Category Filter Strip (All + 6 Physical Taxonomies)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    val isAll = selectedCategory == null
                    CatalogFilterChip(
                        label = "TÜMÜ (${MONOLITH_MECHANICAL_CATALOG.size})",
                        selected = isAll,
                        signalOrange = signalOrange,
                        cardBg = cardBg,
                        borderCol = borderCol,
                        testTag = "catalog_filter_all",
                        onClick = { selectedCategory = null }
                    )
                }
                items(MechTaxonomyCategory.entries) { cat ->
                    val count = MONOLITH_MECHANICAL_CATALOG.count { it.category == cat }
                    CatalogFilterChip(
                        label = "${cat.shortLabel} ($count)",
                        selected = selectedCategory == cat,
                        signalOrange = signalOrange,
                        cardBg = cardBg,
                        borderCol = borderCol,
                        testTag = "catalog_filter_${cat.name.lowercase()}",
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            // 2-Column Tactile Mechanism Cards
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
            ) {
                items(filtered, key = { "${it.bank.code}_${it.face.code}" }) { entry ->
                    val desc = entry.face.descriptorFor(entry.bank)
                    val isCurrent = entry.bank == activeBank && entry.face == activeFace
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) signalOrange.copy(alpha = if (isDark) 0.22f else 0.14f) else cardBg,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) signalOrange else borderCol
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectMechanism(entry.bank, entry.face) }
                            .testTag("catalog_mech_${desc.code}")
                            .semantics { contentDescription = "${desc.code} ${desc.label}, ${entry.mechTag}" }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isCurrent) signalOrange else MaterialTheme.colorScheme.outlineVariant)
                                    )
                                    Text(
                                        text = "${desc.code} · ${entry.bank.code}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (isCurrent) signalOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = entry.category.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 8.5.sp
                                    ),
                                    color = signalOrange.copy(alpha = 0.85f)
                                )
                            }
                            Text(
                                text = desc.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.mechTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogFilterChip(
    label: String,
    selected: Boolean,
    signalOrange: Color,
    cardBg: Color,
    borderCol: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) signalOrange else cardBg,
        border = if (selected) null else BorderStroke(1.dp, borderCol),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}
