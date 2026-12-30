package uk.newbroman.wierszyki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.delay

/* Settings, help, the welcome and the supporter page. */

@Composable
private fun Pick(name: String, on: Boolean, below: String = "", trail: @Composable () -> Unit = {}, choose: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 52.dp).selectable(on, role = Role.RadioButton, onClick = choose), Arrangement.spacedBy(12.dp), Alignment.CenterVertically
        ) {
            RadioButton(on, null)
            Column {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                if (below.isNotEmpty()) Quiet(below)
            }
        }
        trail()
    }

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    var languages by rememberSaveable { mutableStateOf(false) }
    Page {
        item { Heading(app.t("set.uiLang")) }
        if (languages) item { LanguageList { languages = false } }
        else item { Entry(Language.ALL.getValue(app.language.code), { languages = true }, lead = { Sign(R.drawable.ic_language) }) }

        item { Heading(app.t("theme")) }
        item {
            Column(Modifier.selectableGroup()) {
                Look.entries.forEach { l -> Pick(app.t("theme." + l.name.lowercase()), app.store.look == l) { app.store.chooseLook(l) } }
            }
        }

        item { Heading(app.t("voice.pick")) }
        item { VoiceChoice() }

        item { Heading(app.t("set.speed")) }
        item { SpeedRow() }

        item { Heading(app.t("set.backup")) }
        item { Quiet(app.t("set.backupBlurb")) }
        item {
            Buttons {
                SideButton(app.t("set.export"), { app.phone.saveBackup() }, icon = R.drawable.ic_save)
                SideButton(app.t("set.import"), { app.phone.pickBackup() }, icon = R.drawable.ic_review)
            }
        }
    }
}

@Composable
fun LanguageList(chosen: () -> Unit) {
    val app = LocalApp.current
    Column(Modifier.selectableGroup()) {
        Language.ALL.forEach { (code, name) -> Pick(name, code == app.language.code) { chosen(); app.phone.chooseLanguage(code) } }
    }
}

/** The phone's own Polish voices (Martin, 30 Dec 2026), numbered, because the phone gives them only codes. */
@Composable
fun VoiceChoice() {
    val app = LocalApp.current
    val voices = app.voice.voices
    val sample = app.t("voice.sample")
    LaunchedEffect(Unit) { repeat(4) { app.voice.look(); delay(1500) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            app.voice.hasPolish == false -> {
                Text(app.t("voice.none"))
                Buttons {
                    SideButton(app.t("menu.settings"), { app.phone.openVoiceSettings() }, icon = R.drawable.ic_open)
                    SideButton(app.t("voice.refresh"), { app.voice.refresh() }, icon = R.drawable.ic_review)
                }
            }
            voices.size > 1 -> Column(Modifier.selectableGroup()) {
                Pick(app.t("voice.default"), voices.none { it.name == app.store.voice }, trail = { ListenIcon("voice/", listOf(Say("", sample)), app.t("voice.default")) }) {
                    app.store.chooseVoice("")
                }
                voices.forEach { v ->
                    val name = app.t("voice.n").replace("{n}", "${v.number}")
                    Pick(name, app.store.voice == v.name, if (v.online) app.t("voice.net") else "", { VoiceSample(v, sample, name) }) {
                        app.store.chooseVoice(v.name)
                        app.voice.stop()
                        app.voice.play("voice/${v.name}", listOf(Say("", sample)), v.name)
                    }
                }
            }
            else -> {
                Text(app.t("voice.found"))
                ListenButton("voice/", listOf(Say("", sample)), text = app.t("voice.test"))
            }
        }
    }
}

@Composable
private fun VoiceSample(v: PolishVoice, sample: String, name: String) {
    val app = LocalApp.current
    val tag = "voice/${v.name}"
    val on = app.voice.saying == tag
    androidx.compose.material3.FilledTonalIconButton({ app.voice.play(tag, listOf(Say("", sample)), v.name) }, Modifier.size(48.dp)) {
        Sign(if (on) R.drawable.ic_stop else R.drawable.ic_listen, if (on) app.t("auto.stop") else "${app.x("Listen")}: $name")
    }
}

/** The first page a new learner sees, and the guide in the menu after that. */
@Composable
fun GuideScreen(first: Boolean) {
    val app = LocalApp.current
    var languages by rememberSaveable { mutableStateOf(false) }
    // The way on stays in view: the list of voices above it can be long
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f)) { Page(gap = 16.dp) {
            item { Text(app.t("welcome.intro"), style = MaterialTheme.typography.bodyLarge) }
            if (first) {
                if (languages) item { LanguageList { languages = false } }
                else item { Entry(Language.ALL.getValue(app.language.code), { languages = true }, below = app.t("lang.label"), lead = { Sign(R.drawable.ic_language) }) }
            }
            items(listOf("1" to R.drawable.ic_book, "2" to R.drawable.ic_listen, "3" to R.drawable.ic_mic, "4" to R.drawable.ic_quiz)) { (n, icon) ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                    Sign(icon, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(app.t("welcome.p${n}t"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                        Text(app.t("welcome.p${n}b"))
                    }
                }
            }
            item { Heading(app.t("voice.title")); VoiceChoice() }
            item { Text(app.t("help.nav")) }
            item { Quiet(app.t("guide.end")) }
        } }
        BigButton(app.t("welcome.start"), { if (first) app.store.markWelcomed() else app.nav.top(Nav.HOME) }, Modifier.padding(16.dp, 8.dp).widthIn(max = 640.dp).fillMaxWidth())
    }
}

@Composable
fun HelpScreen() {
    val app = LocalApp.current
    Page {
        listOf("help.h1" to "help.nav", "help.h2" to "help.b2", "help.h3" to "help.b3", "help.h4" to "help.b4").forEach { (h, b) ->
            item { Heading(app.t(h)); Text(app.t(b)) }
        }
        item { Heading(app.t("about.h")); Text(app.t("about.b")) }
        item {
            Column {
                QuietButton(app.t("about.privacy"), { app.phone.open("https://newbroman.github.io/Wiersyzki/privacy.html") }, icon = R.drawable.ic_open)
                QuietButton(app.t("about.terms"), { app.phone.open("https://newbroman.github.io/Wiersyzki/terms.html") }, icon = R.drawable.ic_open)
                if (app.support.fromPlay) QuietButton(app.t("about.feedback"), { app.phone.openStorePage() }, icon = R.drawable.ic_open)
            }
        }
        if (app.support.fromPlay) item { HorizontalDivider(Modifier.padding(vertical = 8.dp)); Heading(app.t("support.title")); Supporting() }
        item { Quiet("${app.t("set.version")} ${app.phone.version}", Modifier.fillMaxWidth().padding(top = 16.dp), TextAlign.Center) }
    }
}

@Composable
fun SupportScreen() = Page { item { Supporting() } }

@Composable
private fun Supporting() {
    val app = LocalApp.current
    LaunchedEffect(Unit) { app.support.refresh() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(app.t("support.b"))
        if (app.support.said.isNotEmpty()) Text(
            app.t("support." + app.support.said), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium
        )
        if (app.support.levels.isEmpty()) Quiet(app.t("support.wait"))
        app.support.levels.forEach { l -> SideButton("${l.name}: ${l.price}", { app.support.buy(l.id) }, Modifier.fillMaxWidth()) }
    }
}
