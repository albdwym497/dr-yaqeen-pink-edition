package com.dryaqeen.app.presentation.spiritual

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.domain.model.DhikrSection
import com.dryaqeen.app.domain.model.ZadYaqeenCatalog
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.Pink3DBackdrop
import com.dryaqeen.app.presentation.theme.Pink3DCard
import com.dryaqeen.app.presentation.theme.RoseGold
import com.dryaqeen.app.presentation.theme.RoseSuccess
import com.dryaqeen.app.presentation.theme.UltimateBadgePill
import kotlinx.coroutines.launch

/**
 * «زاد يقين» — Calm, refined Pink 3D spiritual corner with all 7 requested sections:
 * Morning, Evening, Seeking Knowledge, Before Study, Before Exam, Anxiety, and After Study.
 * Strictly separates Quran, authenticated Sunnah narrations, and labeled general duas.
 */
@Composable
fun ZadYaqeenScreen() {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedSection by remember { mutableStateOf<DhikrSection?>(null) }
    val counts = remember { mutableStateMapOf<String, Int>() }

    val items = remember(selectedSection) {
        if (selectedSection == null) ZadYaqeenCatalog.items
        else ZadYaqeenCatalog.itemsInSection(selectedSection!!)
    }

    Pink3DBackdrop {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Pink3DCard(glassmorphic = true, elevationDp = 8.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("زاد يقين", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                UltimateBadgePill("نصوص موثّقة بمصدرها")
                            }
                            Text(
                                "آيات قرآنية وأذكار وأدعية صحيحة مرتبة لأوقات الدراسة والامتحانات، مع تمييز واضح بين القرآن والحديث الثابت والدعاء العام.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSection == null,
                                onClick = { selectedSection = null },
                                label = { Text("الكل (${ZadYaqeenCatalog.items.size})") },
                            )
                        }
                        items(DhikrSection.entries) { section ->
                            FilterChip(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                label = { Text(section.labelAr) },
                            )
                        }
                    }
                }

                if (selectedSection == DhikrSection.BEFORE_EXAM) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                text = ZadYaqeenCatalog.EXAM_NOTICE_AR,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                items(items, key = { it.id }) { item ->
                    val badgeColor = when (item.category) {
                        DhikrCategory.QURAN -> RoseSuccess
                        DhikrCategory.SUNNAH -> DeepRose
                        DhikrCategory.DUA -> Color(0xFF7D557C)
                    }
                    val currentCount = counts[item.id] ?: 0
                    Pink3DCard(
                        accentColor = badgeColor,
                        elevationDp = 6.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp)) {
                                    Text(
                                        "${item.category.labelAr} · ${item.section.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = item.arabicText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = MaterialTheme.typography.titleMedium.lineHeight * 1.25f,
                            )
                            Text(
                                text = "المصدر: ${item.sourceCitation}",
                                style = MaterialTheme.typography.labelMedium,
                                color = DustyRose,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = item.authenticityNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (item.repeatCount > 1) {
                                    OutlinedButton(onClick = {
                                        counts[item.id] = if (currentCount >= item.repeatCount) 0 else currentCount + 1
                                    }) {
                                        Text("التكرار: $currentCount / ${item.repeatCount}")
                                    }
                                    if (currentCount > 0) {
                                        IconButton(onClick = { counts[item.id] = 0 }) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "تصفير العداد", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "زاد يقين",
                                            "${item.arabicText}\n— ${item.sourceCitation}\n(${item.authenticityNote})",
                                        ),
                                    )
                                    scope.launch { snackbar.showSnackbar("تم نسخ النص مع مصدره.") }
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", tint = DeepRose)
                                }
                                IconButton(onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${item.arabicText}\n— ${item.sourceCitation}\n(${item.authenticityNote})")
                                    }
                                    context.startActivity(Intent.createChooser(intent, "مشاركة من زاد يقين"))
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة", tint = RoseGold)
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}
