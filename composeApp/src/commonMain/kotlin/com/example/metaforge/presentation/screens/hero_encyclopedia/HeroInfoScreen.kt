package com.example.metaforge.presentation.screens.hero_encyclopedia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.asPercent
import com.example.metaforge.core.util.asPoints
import com.example.metaforge.core.util.ordinal
import com.example.metaforge.core.util.shortDate
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatType
import com.example.metaforge.domain.model.TrendPoint
import com.example.metaforge.presentation.components.Blade
import com.example.metaforge.presentation.components.BladeScale
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.Credit
import com.example.metaforge.presentation.components.CutShape
import com.example.metaforge.presentation.components.EmptyCut
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.FittingText
import com.example.metaforge.presentation.components.Heat
import com.example.metaforge.presentation.components.HeroCard
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.NetPicture
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.RateCurve
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.screens.heroselect.HeroInfoUiState
import com.example.metaforge.presentation.screens.heroselect.HeroInfoViewModel
import com.example.metaforge.presentation.screens.heroselect.Relation
import com.example.metaforge.presentation.screens.home.words
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

/** The large picture is cut flatter than the tiles, or it would lose half of itself. */
private const val ART_SLANT = 0.16f
private val ArtStrip = 7.dp

/** Everything about one hero: how strong it is, how that changed, whom it beats and who beats it. */
@Composable
fun HeroInfoScreen(
    heroId: Int,
    onNavigateBack: () -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    viewModel: HeroInfoViewModel = koinViewModel()
) {
    LaunchedEffect(heroId) { viewModel.load(heroId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hero = state.hero

    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink)) {
        if (hero == null) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHead("Hero", onNavigateBack)
                state.message?.let { ErrorMessage(it) } ?: LoadingIndicator(message = "Getting the hero")
            }
        } else if (isOnItsSide) {
            val artWidth = maxWidth * 0.4f
            Row {
                Box(Modifier.width(artWidth).fillMaxHeight()) {
                    Art(hero, state.profile?.artUrl.orEmpty(), Modifier.fillMaxSize())
                    BackPlate(onNavigateBack)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 10.dp)) {
                    About(state, hero, viewModel::showRank, onNavigateToHeroInfo)
                }
            }
        } else {
            val scroll = rememberScrollState()
            val high = min(maxWidth, maxHeight * 0.54f)
            Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(high)) {
                    Art(hero, state.profile?.artUrl.orEmpty(), Modifier.fillMaxSize())
                    BackPlate(onNavigateBack)
                }
                About(state, hero, viewModel::showRank, onNavigateToHeroInfo)
            }
            NameBar(hero.name, scroll, high, onNavigateBack)
        }
    }
}

// ─── PICTURE ─────────────────────────────────────────────────────────────────

@Composable
private fun Art(hero: HeroMetaEntry, artUrl: String, modifier: Modifier) {
    val tier = hero.tier.takeIf { hero.isRated }
    BoxWithConstraints(modifier) {
        HeroCut(hero.portraitUrl, hero.name, Modifier.fillMaxSize(), tier = tier, strip = ArtStrip, slant = ART_SLANT)
        if (artUrl.isNotBlank()) {
            NetPicture(artUrl, Modifier.fillMaxSize().clip(CutShape(inset = if (tier != null) ArtStrip else 0.dp, slant = ART_SLANT)))
        }
        // The clock and the battery stay readable on any picture.
        val shade = MFColors.Ink
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind {
            drawRect(Brush.verticalGradient(0f to shade.copy(alpha = 0.8f), 1f to Color.Transparent))
        })
        if (tier != null) {
            val wide = maxOf(84.dp, maxWidth * 0.2f)
            val right = maxWidth - 16.dp
            TierTag(tier, (right - wide) * ART_SLANT, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp).size(wide, right * ART_SLANT))
        }
    }
}

/** The tier letters on a piece of the strip, hanging below the cut. [high] is the height of its upright sides. */
@Composable
private fun TierTag(tier: HeroTier, high: Dp, modifier: Modifier) {
    val color = MFColors.tier(tier)
    Box(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Tier ${tier.label}" }.drawBehind {
            val rise = size.height - high.toPx()
            val over = 1.dp.toPx()
            drawPath(Path().apply {
                moveTo(0f, rise - over); lineTo(size.width, -over); lineTo(size.width, high.toPx()); lineTo(0f, size.height); close()
            }, color)
        },
        contentAlignment = Alignment.Center
    ) {
        val letters = with(LocalDensity.current) { (high * 0.86f).toSp() }
        Text(tier.label, style = MFType.head(letters), color = MFColors.OnTier, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BackPlate(onBack: () -> Unit) {
    Box(Modifier.statusBarsPadding().background(MFColors.Ink)) { Tool(Signs.Back, "Back", onBack) }
}

/** Takes the place of the picture when that is scrolled away. */
@Composable
private fun NameBar(name: String, scroll: ScrollState, artHeight: Dp, onBack: () -> Unit) {
    val limit = with(LocalDensity.current) { (artHeight - 40.dp).toPx() }
    val isPast by remember(scroll, limit) { derivedStateOf { scroll.value > limit } }
    AnimatedVisibility(isPast, enter = fadeIn(), exit = fadeOut()) {
        ScreenHead(name, onBack, Modifier.background(MFColors.Ink).statusBarsPadding())
    }
}

// ─── WORDS AND FIGURES ───────────────────────────────────────────────────────

private val Figures = listOf(StatType.WIN_RATE to "Wins", StatType.BAN_RATE to "Banned", StatType.PICK_RATE to "Picked")

private fun rate(of: StatType, win: Float?, ban: Float?, pick: Float?) = when (of) {
    StatType.WIN_RATE -> win
    StatType.BAN_RATE -> ban
    StatType.PICK_RATE -> pick
}

/** A rate as a sentence. */
private fun meaning(figure: StatType, rate: Float, rank: String): String = when (figure) {
    StatType.WIN_RATE -> "Wins ${rate.asPercent()} of its matches in $rank."
    StatType.BAN_RATE -> "Is banned in ${rate.asPercent()} of $rank matches."
    StatType.PICK_RATE -> "Is ${rate.asPercent()} of all picks in $rank."
}

private fun HeroMetaEntry.rate(of: StatType) = rate(of, winRate, banRate, pickRate)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun About(state: HeroInfoUiState, hero: HeroMetaEntry, onRank: (RankTier) -> Unit, onHero: (Int) -> Unit) {
    var figure by rememberSaveable { mutableStateOf(StatType.WIN_RATE) }
    Column(Modifier.widthIn(max = 552.dp).fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints { FittingText(hero.name, MFType.name(58.sp.capped()), maxWidth, Modifier.semantics { heading() }) }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            hero.lanes.forEach { lane ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LaneGlyph(lane, MFColors.Text, size = 20.dp)
                    Text(lane.displayName, style = MFType.strong(15.sp), color = MFColors.Text)
                }
            }
            if (hero.heroClass.isNotBlank()) Text(hero.heroClass, style = MFType.text(15.sp), color = MFColors.Dim)
        }
        val story = state.profile?.story.orEmpty()
        if (story.isNotBlank()) Text(story, style = MFType.text(15.sp), color = MFColors.Dim, modifier = Modifier.padding(top = 8.dp))

        Spacer(Modifier.height(20.dp))
        if (hero.isRated) {
            Blade(26.dp, letters = 17.sp, marker = BladeScale.position(state.place, state.total))
            Spacer(Modifier.height(5.dp))
            Text("${ordinal(state.place + 1)} strongest of ${state.total} heroes in ${state.scope.words}", style = MFType.text(14.sp), color = MFColors.Dim)
        } else Text("Nobody has figures for this hero in ${state.scope.words} yet.", style = MFType.text(15.sp), color = MFColors.Dim)

        Spacer(Modifier.height(20.dp))
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Figures.forEach { (type, word) ->
                val rate = hero.rate(type)
                ChoicePlate(type == figure, { figure = type }, Modifier.weight(1f).heightIn(min = 80.dp), enabled = rate != null) { ink ->
                    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(rate?.asPercent() ?: "–", style = MFType.head(31.sp.capped()), color = ink, maxLines = 1)
                        Text(word, style = MFType.text(14.sp.capped(1.4f)), color = ink, maxLines = 1)
                    }
                }
            }
        }
        hero.rate(figure)?.let {
            Text(meaning(figure, it, state.scope.rank.label), style = MFType.text(15.sp), color = MFColors.Text, modifier = Modifier.padding(top = 9.dp))
        }
        val word = Figures.first { it.first == figure }.second
        Curve(state, figure, word)
        Ranks(state, hero, figure, onRank)

        val relations = state.relations
        // The numbers are explained once, where they first appear.
        val isMeasured = listOfNotNull(relations?.beats, relations?.losesTo, relations?.worksWith).any { list -> list.any { it.gain != null } }
        Others("Strong against", relations?.beats, onHero, if (isMeasured) "The number says how many more of 100 matches it wins than usual." else null)
        Others("Weak against", relations?.losesTo, onHero)
        Others("Works well with", relations?.worksWith, onHero)
        Spacer(Modifier.height(26.dp))
        Credit()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Curve(state: HeroInfoUiState, figure: StatType, word: String) {
    val trend = state.trend
    var chosen by remember(trend) { mutableStateOf<Int?>(null) }
    if (trend.size < 2 && !state.isTrendLoading) {
        val why = if (state.isOnline) "is not available right now" else "needs a connection"
        Text("The curve of the last 30 days $why.", style = MFType.text(14.sp), color = MFColors.Dim, modifier = Modifier.padding(top = 16.dp))
        return
    }
    val rates = remember(trend, figure) { trend.map { rate(figure, it.winRate, it.banRate, it.pickRate) ?: 0f } }
    Spacer(Modifier.height(24.dp))
    PartHead(
        "$word, last ${trend.size.takeIf { it > 1 } ?: 30} days",
        note = chosen?.let { "${shortDate(trend[it].date)}: ${rates[it].asPercent()}" } ?: state.scope.rank.shortName,
        noteColor = if (chosen != null) MFColors.Text else MFColors.Dim
    )
    Spacer(Modifier.height(8.dp))
    Box(Modifier.fillMaxWidth().height(176.dp)) {
        if (trend.size > 1) RateCurve(
            remember(trend) { trend.map(TrendPoint::date) }, rates, "$word over ${trend.size} days", chosen, { chosen = it },
            Modifier.fillMaxSize().alpha(if (state.isTrendLoading) 0.5f else 1f)
        ) else Heat(Modifier.align(Alignment.Center).size(148.dp, 14.dp))
    }
}

@Composable
private fun Ranks(state: HeroInfoUiState, hero: HeroMetaEntry, figure: StatType, onRank: (RankTier) -> Unit) {
    Spacer(Modifier.height(24.dp))
    PartHead("In every rank", note = "last ${state.scope.period.label}")
    Spacer(Modifier.height(9.dp))
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        RankTier.entries.forEach { rank ->
            val rate = if (rank == state.scope.rank) hero.rate(figure)
            else state.otherRanks[rank]?.let { rate(figure, it.winRate, it.banRate, it.pickRate) }
            ChoicePlate(rank == state.scope.rank, { onRank(rank) }, Modifier.weight(1f).heightIn(min = 60.dp), enabled = rate != null) { ink ->
                Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(rank.shortName, style = MFType.text(13.5.sp.capped()), color = ink, maxLines = 1)
                    Text(rate?.asPercent() ?: "–", style = MFType.strong(16.sp.capped()), color = ink, maxLines = 1)
                }
            }
        }
    }
    if (state.notice != null) Text(state.notice, style = MFType.text(14.sp), color = MFColors.RedText, modifier = Modifier.padding(top = 8.dp))
}

/** Five heroes in a row; empty plates keep their places until they are known. */
@Composable
private fun Others(title: String, heroes: List<Relation>?, onHero: (Int) -> Unit, about: String? = null) {
    if (heroes != null && heroes.isEmpty()) return
    Spacer(Modifier.height(24.dp))
    PartHead(title)
    if (about != null) Text(about, style = MFType.text(14.sp), color = MFColors.Dim, modifier = Modifier.padding(top = 2.dp))
    Spacer(Modifier.height(9.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        heroes?.forEach { (hero, gain) -> HeroCard(hero, { onHero(hero.id) }, Modifier.weight(1f), note = gain?.asPoints()) }
        repeat(5 - (heroes?.size ?: 0)) {
            if (heroes != null) Spacer(Modifier.weight(1f))
            else Column(Modifier.weight(1f)) {
                EmptyCut(MFColors.Plate, Modifier.fillMaxWidth().aspectRatio(0.9f))
                Spacer(Modifier.height(38.dp))
            }
        }
    }
}
