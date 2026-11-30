package com.monlauncher.tv

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---- Couleurs ----
private val Or = Color(0xFFE6C068)
private val CarteFond = Color.Black.copy(alpha = 0.45f)
private val Blanc = Color.White
// ------------------

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HomeScreen(
    apps: List<TvApp>,
    masquees: Set<String>,
    modeChoix: Boolean,
    onBasculer: (String) -> Unit,
    onModeChoix: () -> Unit,
    homeButtonEnabled: Boolean,
    onLaunch: (TvApp) -> Unit,
    onOpenSettings: () -> Unit,
    onEnableHomeButton: () -> Unit,
    onTestAdhan: () -> Unit,
    onReglages: () -> Unit,
    onLive: () -> Unit,
) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1_000)
        }
    }
    val today = now.toLocalDate()
    // Les prières sont calculées à l'heure locale de la ville choisie
    val version by Reglages.version.collectAsState()
    val ville = remember(version) { Reglages.ville }
    val nowVille = LocalDateTime.now(ville.zone)
    val jourVille = nowVille.toLocalDate()
    val prieres = remember(jourVille, version) { PrayerTimes.forDate(jourVille) }
    val prochaine = remember(jourVille, nowVille.hour, nowVille.minute, version) { PrayerTimes.next(nowVille) }

    val firstTile = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        runCatching { firstTile.requestFocus() }
    }

    Box(Modifier.fillMaxSize()) {
        BackgroundSlideshow()
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 24.dp)) {
            TopBar(now, nowVille, ville, prochaine)
            Spacer(Modifier.height(10.dp))
            PrayerRow(prieres, prochaine)
            Spacer(Modifier.height(6.dp))
            val actions = buildList {
                add("🛠  Réglages" to onReglages)
                add((if (modeChoix) "✅  Terminer" else "✏  Choisir les applis") to onModeChoix)
                add("🔊  Tester l'adhan" to onTestAdhan)
                add("⚙  Paramètres TV" to onOpenSettings)
                if (!homeButtonEnabled) add("🏠  Activer Home" to onEnableHomeButton)
            }
            if (modeChoix) {
                Text(
                    "Clique sur une appli pour l'afficher ou la masquer, puis sur « Terminer ».",
                    color = Or, fontSize = 13.sp,
                )
            }
            val visibles = if (modeChoix) apps else apps.filter { it.packageName !in masquees }
            AppsRow(
                apps = visibles,
                actions = actions,
                masquees = masquees,
                modeChoix = modeChoix,
                onLaunch = { if (modeChoix) onBasculer(it.packageName) else onLaunch(it) },
                onLongPress = { onBasculer(it.packageName) },
                onLive = onLive,
                firstTile = firstTile,
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().height(150.dp)) {
                DouaCard(nowVille, prieres, Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(16.dp))
                HadithCard(today, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

// ---------------- En-tête : heure, dates, prochaine prière ----------------

@Composable
private fun TopBar(now: LocalDateTime, nowVille: LocalDateTime, ville: Ville, prochaine: NextPrayer) {
    val today = now.toLocalDate()
    val hijri = remember(today) { Hijri.of(today) }
    val evenement = remember(today) { Hijri.nextEvents(today, 1).firstOrNull() }
    val dateFr = now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.CANADA_FRENCH))
        .replaceFirstChar { it.uppercase() }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column {
            Text(now.format(HHMM), color = Blanc, fontSize = 48.sp, fontWeight = FontWeight.Light, lineHeight = 52.sp)
            Text(dateFr, color = Blanc.copy(alpha = 0.85f), fontSize = 16.sp)
            Text("${Hijri.formatFr(hijri)}   ·   ${Hijri.formatAr(hijri)}", color = Or, fontSize = 16.sp)
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            val horsFuseau = ville.zone.rules.getOffset(java.time.Instant.now()) !=
                java.time.ZoneId.systemDefault().rules.getOffset(java.time.Instant.now())
            Text("Prochaine prière · ${ville.nom}" + if (horsFuseau) " (heure locale)" else "", color = Blanc.copy(alpha = 0.7f), fontSize = 13.sp)
            Text(
                "${prochaine.prayer.nameFr}  ${prochaine.at.format(HHMM)}",
                color = Or, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
            )
            val adhan = if (prochaine.prayer.nameFr in Reglages.prieresAdhan) "  ·  🔊 adhan" else ""
            Text(compteARebours(nowVille, prochaine.at) + adhan, color = Blanc, fontSize = 15.sp)
            evenement?.let { (nom, jours) ->
                Text(
                    if (jours == 0L) "$nom : aujourd'hui" else "$nom dans $jours jours",
                    color = Blanc.copy(alpha = 0.7f), fontSize = 13.sp,
                )
            }
        }
    }
}

private fun compteARebours(now: LocalDateTime, at: LocalDateTime): String {
    val minutes = (Duration.between(now, at).seconds + 59) / 60
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "dans $h h ${m.toString().padStart(2, '0')}" else "dans $m min"
}

// ---------------- Heures de prière ----------------

@Composable
private fun PrayerRow(prieres: List<Prayer>, prochaine: NextPrayer) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        prieres.forEach { p ->
            val active = p.nameFr == prochaine.prayer.nameFr
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Or else CarteFond)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(p.nameAr, color = if (active) Color.Black else Or, fontSize = 14.sp)
                Text(p.nameFr, color = if (active) Color.Black else Blanc.copy(alpha = 0.85f), fontSize = 13.sp)
                Text(
                    p.time.format(HHMM),
                    color = if (active) Color.Black else Blanc,
                    fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// ---------------- Applications ----------------

@Composable
private fun AppsRow(
    apps: List<TvApp>,
    actions: List<Pair<String, () -> Unit>>,
    masquees: Set<String>,
    modeChoix: Boolean,
    onLaunch: (TvApp) -> Unit,
    onLongPress: (TvApp) -> Unit,
    onLive: () -> Unit,
    firstTile: FocusRequester,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        item(key = "live") {
            Card(
                onClick = onLive,
                modifier = Modifier.width(160.dp).aspectRatio(16f / 9f).focusRequester(firstTile),
                scale = CardDefaults.scale(focusedScale = 1.12f),
                border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Or))),
                colors = CardDefaults.colors(containerColor = Color(0xE6101010)),
            ) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🕋", fontSize = 26.sp)
                    Text("La Mecque en direct", color = Or, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
            AppTile(
                app = app,
                masquee = modeChoix && app.packageName in masquees,
                modeChoix = modeChoix,
                onClick = { onLaunch(app) },
                onLongClick = { onLongPress(app) },
                modifier = Modifier
                    .width(160.dp)
            )
        }
        items(actions.size) { i ->
            val (titre, action) = actions[i]
            Card(
                onClick = action,
                modifier = Modifier.width(160.dp).aspectRatio(16f / 9f),
                scale = CardDefaults.scale(focusedScale = 1.12f),
                border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Or))),
                colors = CardDefaults.colors(containerColor = Color(0xCC00452A)),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(titre, color = Blanc, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun AppTile(
    app: TvApp,
    masquee: Boolean,
    modeChoix: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.aspectRatio(16f / 9f),
        scale = CardDefaults.scale(focusedScale = 1.12f),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Or))),
        colors = CardDefaults.colors(containerColor = Color(0xCC1C2A22)),
    ) {
      Box(Modifier.fillMaxSize()) {
        if (app.isBanner) {
            Image(app.image, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Column(
                Modifier.fillMaxSize().padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(app.image, null, Modifier.size(40.dp))
                Spacer(Modifier.height(4.dp))
                Text(app.label, color = Blanc, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (modeChoix) {
            Box(
                Modifier.fillMaxSize()
                    .background(if (masquee) Color.Black.copy(alpha = 0.7f) else Color.Transparent)
            )
            Text(
                if (masquee) "✗ Masquée" else "✓",
                color = if (masquee) Color(0xFFFF8A80) else Or,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            )
        }
      }
    }
}

// ---------------- Dou'a et hadith ----------------

@Composable
private fun DouaCard(now: LocalDateTime, prieres: List<Prayer>, modifier: Modifier) {
    val liste = IslamicContent.ADHKAR
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Config.DUREE_DOUA_SECONDES * 1000L)
            index = (index + 1) % liste.size
        }
    }
    // Dans les 30 minutes après une prière, le titre l'indique
    val heure = now.toLocalTime()
    val derniere = prieres.filter { it.isPrayer }.lastOrNull {
        !it.time.isAfter(heure) && Duration.between(it.time, heure).toMinutes() < 30
    }
    val titre = derniere?.let { "Adhkar après ${it.nameFr}" } ?: "Dou'a après la salah"

    InfoCard(titre, "${index + 1}/${liste.size}", modifier) {
        Crossfade(targetState = liste[index], label = "doua") { TexteIslamique(it) }
    }
}

@Composable
private fun HadithCard(today: LocalDate, modifier: Modifier) {
    val h = IslamicContent.HADITHS[today.dayOfYear % IslamicContent.HADITHS.size]
    InfoCard("Hadith du jour", null, modifier) { TexteIslamique(h) }
}

@Composable
private fun InfoCard(
    titre: String,
    badge: String?,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CarteFond)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(titre, color = Or, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            badge?.let { Text(it, color = Blanc.copy(alpha = 0.5f), fontSize = 12.sp) }
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
private fun TexteIslamique(t: Texte) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            t.arabe,
            color = Blanc,
            fontSize = t.tailleArabe.sp,
            lineHeight = (t.tailleArabe * 1.45f).sp,
            textAlign = TextAlign.Right,
            style = TextStyle(textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            t.francais,
            color = Blanc.copy(alpha = 0.85f),
            fontSize = 13.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(t.source, color = Or.copy(alpha = 0.8f), fontSize = 11.sp)
    }
}
