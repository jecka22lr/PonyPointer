package com.austinauyeung.nyuma.c9.settings.ui

import org.ponydroidos.t.Tr.tr

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.preference.CheckBoxPreference
import android.preference.Preference
import android.preference.PreferenceCategory
import android.preference.PreferenceFragment
import android.preference.PreferenceScreen
import android.preference.SwitchPreference
import android.provider.Settings
import android.text.InputType
import android.view.KeyEvent
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.austinauyeung.nyuma.c9.BuildConfig
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.ApplicationConstants
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.constants.GridConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuConnection
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuStatus
import com.austinauyeung.nyuma.c9.core.system.SystemInput
import com.austinauyeung.nyuma.c9.core.util.VersionUtil
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.cursor.domain.CursorShape
import com.austinauyeung.nyuma.c9.cursor.domain.IconAlignment
import com.austinauyeung.nyuma.c9.cursor.ui.PointerSkins
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * PonyDroidOS: every settings screen of C9, on the system's own preference list, so the phone's theme, accent and
 * keypad focus apply. One activity per page (extra "page"); "" is the main page.
 */
@Suppress("DEPRECATION")
class SettingsActivity : ComponentActivity() {
    lateinit var state: SettingsState
    private var iconTarget: String? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        state = ViewModelProvider(this, SettingsState.Factory(C9.getInstance().settingsRepository))[SettingsState::class.java]
        state.setToastFunction { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        iconTarget = b?.getString("icon")
        val page = intent.getStringExtra("page") ?: ""
        title = TITLES[page] ?: getString(R.string.settings_title)
        actionBar?.setDisplayHomeAsUpEnabled(page.isNotEmpty())
        if (b == null) fragmentManager.beginTransaction().replace(android.R.id.content, Page()).commit()
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("icon", iconTarget) }
    override fun onOptionsItemSelected(i: MenuItem): Boolean { if (i.itemId == android.R.id.home) { finish(); return true }; return super.onOptionsItemSelected(i) }
    override fun onResume() { super.onResume(); state.updateAccessibilityServiceStatus(C9.isAccessibilityServiceEnabled(this)) }
    /** Opens one of the pages below; every page is this activity with another name. */
    fun open(page: String) = startActivity(Intent(this, SettingsActivity::class.java).putExtra("page", page))

    /** Lets the user choose a picture for the pointer. */
    fun pickIcon(which: String) {
        iconTarget = which
        try {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 1)
        } catch (e: Exception) { Toast.makeText(this, tr(R.string.no_app_can_pick_an_image), Toast.LENGTH_SHORT).show() }
    }

    @Deprecated("framework result, no Compose launcher")
    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        super.onActivityResult(rq, rs, d)
        val uri = d?.data; val t = iconTarget
        if (rq != 1 || rs != RESULT_OK || uri == null || t == null) return
        lifecycleScope.launch {
            try { savePickedImage(this@SettingsActivity, uri, iconPath(state.uiState.value, t), { setIcon(t, null) }) { p -> setIcon(t, p) } }
            catch (e: Exception) { Logger.e("Failed to process picked image", e); Toast.makeText(this@SettingsActivity, tr(R.string.could_not_read_that_image), Toast.LENGTH_SHORT).show() }
        }
    }

    /** Where the picture for this kind of pointer is, or null. */
    fun iconPath(u: SettingsUiState, t: String) = when (t) { "icon_cursor" -> u.cursorImagePath; "icon_click" -> u.clickableImagePath; else -> u.scrollToggleImagePath }
    /** Remembers that picture, or forgets it. */
    fun setIcon(t: String, p: String?) = state.updatePreference(p) { s, v -> when (t) {
        "icon_cursor" -> s.copy(cursorImagePath = v); "icon_click" -> s.copy(clickableImagePath = v); else -> s.copy(scrollToggleImagePath = v) } }

    companion object {
        val TITLES get() = mapOf("grid" to tr(R.string.grid_cursor), "cursor" to tr(R.string.standard_cursor), "hide" to tr(R.string.auto_hide), "gesture" to tr(R.string.gestures), "scroll" to tr(R.string.scrolling),
            "zoom" to tr(R.string.zoom), "dev" to tr(R.string.developer_options), "keys" to tr(R.string.scroll_buttons), "skin" to tr(R.string.pointer_skin), "icon_cursor" to tr(R.string.cursor_icon),
            "icon_click" to tr(R.string.clickable_spot_icon), "icon_scroll" to tr(R.string.scroll_mode_icon))
    }

    /** The settings themselves, built in code as an ordinary Android settings page. */
    class Page : PreferenceFragment() {
        private val a get() = activity as SettingsActivity
        private val st get() = a.state
        private val u get() = st.uiState.value
        private val fresh = ArrayList<() -> Unit>()
        private var group: PreferenceCategory? = null
        private var shape = ""
        private val page get() = a.intent.getStringExtra("page") ?: ""
        private val inRom get() = SystemInput.available()

        override fun onCreate(b: Bundle?) { super.onCreate(b); build() }

        override fun onActivityCreated(b: Bundle?) {
            super.onActivityCreated(b)
            a.lifecycleScope.launch { st.uiState.collect { if (isAdded) { if (shapeNow() != shape) build() else fresh.forEach { it() } } } }
        }

        /** Rows that come and go; anything else is updated in place, so the d-pad stays where it is. */
        private fun shapeNow() = "${u.useAdvancedScrolling}|${u.activationDuration == 0L}|${u.isAccessibilityServiceEnabled}|${u.enableShizukuIntegration}|${u.forceSmootherGestures}|" +
            "${note(u.cursorActivationKey, cursorReservedKeys(u.controlScheme))}|${note(u.gridActivationKey, GRID_RESERVED_KEYS)}"

        /** Builds the page and keeps the highlighted row. */
        private fun build() {
            val list = view?.findViewById<ListView>(android.R.id.list); val pos = list?.selectedItemPosition ?: -1
            shape = shapeNow(); fresh.clear(); group = null
            preferenceScreen = preferenceManager.createPreferenceScreen(a)
            when (page) {
                "" -> main(); "grid" -> grid(); "cursor" -> cursor(); "hide" -> hide(); "gesture" -> gesture(); "scroll" -> scroll()
                "zoom" -> zoom(); "dev" -> dev(); "keys" -> keys(); "skin" -> skin(); else -> icon(page)
            }
            fresh.forEach { it() }
            if (list != null && pos >= 0) list.post { list.setSelection(minOf(pos, list.count - 1)) }
        }

        // ------------------------------------------------------------ rows
        private fun cat(t: String) { group = PreferenceCategory(a).also { it.title = t; (preferenceScreen as PreferenceScreen).addPreference(it) } }
        /** Adds a row; "on" says when it can be used. */
        private fun <T : Preference> add(p: T, t: String, on: () -> Boolean = { true }): T {
            p.isPersistent = false; p.title = t
            (group ?: preferenceScreen).addPreference(p); fresh += { p.isEnabled = on() }; return p
        }
        /** A row that opens something. */
        private fun row(t: String, sub: () -> String?, on: () -> Boolean = { true }, click: () -> Unit) {
            val p = add(Preference(a), t, on); fresh += { p.summary = sub() }; p.setOnPreferenceClickListener { click(); true }
        }
        /** A row that is only to read. */
        private fun text(t: String) { val p = add(Preference(a), t); p.isSelectable = false }
        /** A switch, with a warning first where one is needed. */
        private fun switch(t: String, sub: String, get: () -> Boolean, on: () -> Boolean = { true }, warn: String? = null, set: (Boolean) -> Unit) {
            val p = add(SwitchPreference(a), t, on); p.summary = sub; fresh += { p.isChecked = get() }
            p.setOnPreferenceChangeListener { _, v ->
                if (v as Boolean && warn != null) {
                    AlertDialog.Builder(a).setTitle(t).setMessage(warn).setPositiveButton(tr(R.string.turn_on)) { _, _ -> set(true) }.setNegativeButton(android.R.string.cancel, null).show()
                    false
                } else { set(v); true }
            }
        }
        /** Stores a changed setting. */
        private fun <T> up(v: T, f: (OverlaySettings, T) -> OverlaySettings) = st.updatePreference(v, f)

        /** A row with a list to choose from. */
        private fun <T> choice(t: String, opts: () -> List<Pair<T, String>>, get: () -> T, on: () -> Boolean = { true }, sub: (() -> String)? = null, set: (T) -> Unit) {
            row(t, { sub?.invoke() ?: opts().firstOrNull { it.first == get() }?.second ?: "" }, on) {
                val o = opts()
                AlertDialog.Builder(a).setTitle(t).setSingleChoiceItems(o.map { it.second }.toTypedArray(), o.indexOfFirst { it.first == get() }) { d, i -> set(o[i].first); d.dismiss() }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }
        /** A number in steps, as a list: easier than a slider with a d-pad, and every value is spelled out. */
        private fun number(t: String, from: () -> Float, to: () -> Float, steps: () -> Int, get: () -> Float, show: (Float) -> String, on: () -> Boolean = { true }, set: (Float) -> Unit) {
            row(t, { show(get()) }, on) {
                val n = steps() + 1; val lo = from(); val hi = to()
                val v = if (hi <= lo) listOf(lo) else (0..n).map { lo + (hi - lo) * it / n }
                val now = v.indices.minByOrNull { abs(v[it] - get()) } ?: 0
                AlertDialog.Builder(a).setTitle(t).setSingleChoiceItems(v.map(show).toTypedArray(), now) { d, i -> set(v[i]); d.dismiss() }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }

        /** A row with a colour. */
        private fun color(t: String, argb: Boolean, get: () -> String, on: () -> Boolean = { true }, set: (String) -> Unit) {
            val p = add(Preference(a), t, on)
            fresh += {
                p.summary = NAMED.firstOrNull { it.first == get().takeLast(6).uppercase() }?.second ?: "#${get()}"
                val px = (24 * a.resources.displayMetrics.density).toInt()
                p.icon = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setSize(px, px); setStroke(1, Color.GRAY)
                    setColor(try { Color.parseColor("#" + get().takeLast(6)) } catch (e: Exception) { Color.TRANSPARENT })
                }
            }
            p.setOnPreferenceClickListener {
                val names = NAMED.map { it.second } + tr(R.string.other_hex_code)
                AlertDialog.Builder(a).setTitle(t).setSingleChoiceItems(names.toTypedArray(), NAMED.indexOfFirst { it.first == get().takeLast(6).uppercase() }) { d, i ->
                    d.dismiss()
                    if (i < NAMED.size) set((if (argb) get().padStart(8, 'F').take(2) else "") + NAMED[i].first) else hex(t, argb, get(), set)
                }.setNegativeButton(android.R.string.cancel, null).show(); true
            }
        }
        /** Asks for a colour as it is written on the web. */
        private fun hex(t: String, argb: Boolean, now: String, set: (String) -> Unit) {
            val len = if (argb) 8 else 6
            val e = EditText(a).apply { setText(now); setSelectAllOnFocus(true); isSingleLine = true; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
            val m = (20 * resources.displayMetrics.density).toInt()
            val box = LinearLayout(a).apply { setPadding(m, 0, m, 0); addView(e, LinearLayout.LayoutParams(-1, -2)) }
            AlertDialog.Builder(a).setTitle(t).setMessage(if (argb) tr(R.string.t_8_digits_opacity_first_aarrggbb) else tr(R.string.t_6_digits_rrggbb)).setView(box)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val v = e.text.toString().trim().removePrefix("#").uppercase()
                    if (v.length == len && v.all { it in "0123456789ABCDEF" }) set(v) else Toast.makeText(a, tr(R.string.not_a_valid_colour_code), Toast.LENGTH_SHORT).show()
                }.setNegativeButton(android.R.string.cancel, null).show()
        }

        /** The name of a key. */
        private fun keyName(k: Int) = if (k == OverlaySettings.KEY_NONE) tr(R.string.not_set) else KeyEvent.keyCodeToString(k).removePrefix("KEYCODE_").replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        /** What else that key is already used for. */
        private fun note(k: Int, reserved: Map<Int, String>) = if (k == OverlaySettings.KEY_NONE) "" else reserved[k].orEmpty()

        /** A row for a key: the next key that is pressed becomes the one to use. */
        private fun key(t: String, get: () -> Int, taken: () -> Set<Int>, reserved: () -> Map<Int, String> = { emptyMap() }, set: (Int) -> Unit) = row(t, { keyName(get()) }) {
            st.requestHideAllOverlays()
            var timer: CountDownTimer? = null
            val d = AlertDialog.Builder(a).setTitle(t).setMessage(tr(R.string.press_the_key_to_use)).create()
            d.setOnKeyListener { _, code, e ->
                if (code == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) d.dismiss(); return@setOnKeyListener true }
                if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount > 0) return@setOnKeyListener true
                if (code in taken() && code != OverlaySettings.KEY_NONE) st.showToast(tr(R.string.is_already_in_use, keyName(code)))
                else { set(code); st.showToast(if (code in reserved()) tr(R.string.key_set_it_loses_its_other_job) else tr(R.string.key_set)); d.dismiss() }
                true
            }
            d.setOnDismissListener { timer?.cancel() }
            d.show()
            timer = object : CountDownTimer(5000, 1000) {
                override fun onTick(ms: Long) { d.setMessage(tr(R.string.press_the_key_to_use_2, ms / 1000 + 1)) }
                override fun onFinish() { if (d.isShowing) { d.dismiss(); st.showToast(tr(R.string.no_key_set)) } }
            }.start()
        }

        /** A row for choosing apps. */
        private fun apps(t: String, sub: () -> String, on: () -> Boolean = { true }, get: () -> Set<String>, set: (Set<String>) -> Unit) = row(t, { tr(R.string.selected, sub(), get().size) }, on) {
            a.lifecycleScope.launch {
                val all = loadInstalledApps(a.packageManager)
                if (!isAdded) return@launch
                val picked = get().toMutableSet()
                AlertDialog.Builder(a).setTitle(t).setMultiChoiceItems(all.map { it.second }.toTypedArray(), all.map { it.first in picked }.toBooleanArray()) { _, i, c ->
                    if (c) picked += all[i].first else picked -= all[i].first; set(picked.toSet())
                }.setPositiveButton(tr(R.string.done), null).show()
            }
        }

        // ------------------------------------------------------------ pages
        private fun main() {
            if (inRom && u.isAccessibilityServiceEnabled) text(tr(R.string.built_into_ponydroidos_cursor_service_running))
            else row(tr(R.string.accessibility_service), { if (u.isAccessibilityServiceEnabled) tr(R.string.running) else tr(R.string.off_pony_pointer_needs_it_press_to) }) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            if (u.enableShizukuIntegration && !inRom) row(tr(R.string.shizuku_service), { if (ShizukuConnection.statusFlow.value == ShizukuStatus.READY) tr(R.string.ready) else tr(R.string.not_ready) }) {
                if (ShizukuConnection.statusFlow.value == ShizukuStatus.PERMISSION_REQUIRED) ShizukuConnection.requestPermission()
            }
            cat(tr(R.string.cursors))
            row(tr(R.string.standard_cursor), { tr(R.string.key, keyName(u.cursorActivationKey)) }) { a.open("cursor") }
            row(tr(R.string.grid_cursor), { tr(R.string.key, keyName(u.gridActivationKey)) }) { a.open("grid") }
            cat(tr(R.string.behaviour))
            row(tr(R.string.auto_hide), { tr(R.string.hide_and_bring_back_the_cursor_by) }) { a.open("hide") }
            number(tr(R.string.hold_time_to_turn_on), { ApplicationConstants.MIN_ACTIVATION_HOLD_DURATION.toFloat() }, { ApplicationConstants.MAX_ACTIVATION_HOLD_DURATION.toFloat() }, { 4 },
                { u.activationDuration.toFloat() }, { tr(R.string.ms, it.roundToInt()) }) { up(it) { s, v -> s.copy(activationDuration = v.roundToInt().toLong()) } }
            if (u.activationDuration == 0L) text(tr(R.string.at_0_ms_the_keys_only_work))
            if (!inRom) switch(tr(R.string.rotate_buttons_with_orientation), tr(R.string.turn_the_d_pad_and_number_keys), { u.rotateButtonsWithOrientation && u.controlScheme != ControlScheme.TV },
                { u.controlScheme != ControlScheme.TV }) { up(it) { s, v -> s.copy(rotateButtonsWithOrientation = v) } }
            switch(tr(R.string.notification_icon), tr(R.string.show_an_icon_while_the_cursor_is), { u.showNotification }) { up(it) { s, v -> s.copy(showNotification = v) } }
            cat(tr(R.string.gestures))
            row(tr(R.string.gestures), { tr(R.string.style_and_visualization) }) { a.open("gesture") }
            row(tr(R.string.scrolling), { tr(R.string.speed_distance_direction) }) { a.open("scroll") }
            row(tr(R.string.zoom), { tr(R.string.speed_and_distance) }) { a.open("zoom") }
            cat(tr(R.string.advanced))
            row(tr(R.string.developer_options), { tr(R.string.extra_switches) }) { a.open("dev") }
            cat(tr(R.string.about))
            text(tr(R.string.pony_pointer, BuildConfig.VERSION_NAME))
            text(tr(R.string.a_modified_version_of_c9_by_austin))
            text(tr(R.string.apache_license_2_0_original_github_com))
            text(tr(R.string.report_problems_to_ponydroidos_not_to_c9))
        }

        /** Which key starts it, and how long to hold it. */
        private fun activation(get: () -> Int, other: () -> Int, reserved: () -> Map<Int, String>, set: (Int) -> Unit) {
            cat(tr(R.string.turn_on_with))
            key(tr(R.string.key_2), get, { setOf(other()) }, reserved, set)
            val n = note(get(), reserved()); if (n.isNotEmpty()) text(tr(R.string.this_key_no_longer_does, n))
            row(tr(R.string.clear_the_key), { null }, { get() != OverlaySettings.KEY_NONE }) { st.requestHideAllOverlays(); set(OverlaySettings.KEY_NONE) }
        }

        /** The page for the ordinary pointer. */
        private fun cursor() {
            activation({ u.cursorActivationKey }, { u.gridActivationKey }, { cursorReservedKeys(u.controlScheme) }) { st.updateCursorActivationKey(it) }
            cat(tr(R.string.behaviour))
            choice(tr(R.string.control_scheme), { listOf(ControlScheme.STANDARD to tr(R.string.d_pad_moves_numbers_scroll), ControlScheme.SWAPPED to tr(R.string.numbers_move_d_pad_scrolls), ControlScheme.DPAD_TOGGLE to tr(R.string.d_pad_does_both),
                ControlScheme.NUMPAD_TOGGLE to tr(R.string.numbers_do_both), ControlScheme.TV to tr(R.string.tv_own_scroll_buttons)) }, { u.controlScheme }) { up(it) { s, v -> s.copy(controlScheme = v) } }
            row(tr(R.string.scroll_buttons), { tr(R.string.only_for_the_tv_scheme) }, { u.controlScheme == ControlScheme.TV }) { a.open("keys") }
            choice(tr(R.string.at_the_screen_edge), { listOf(ScreenEdgeBehavior.NONE to tr(R.string.stop), ScreenEdgeBehavior.WRAP_AROUND to tr(R.string.come_out_on_the_other_side), ScreenEdgeBehavior.AUTO_SCROLL to tr(R.string.scroll)) },
                { u.cursorEdgeBehavior }) { up(it) { s, v -> s.copy(cursorEdgeBehavior = v) } }
            number(tr(R.string.speed), { CursorConstants.MIN_SPEED.toFloat() }, { CursorConstants.MAX_SPEED.toFloat() }, { 8 }, { u.cursorSpeed.toFloat() }, { "${it.roundToInt()}" }) { up(it) { s, v -> s.copy(cursorSpeed = v.roundToInt()) } }
            number(tr(R.string.acceleration), { CursorConstants.MIN_ACCELERATION.toFloat() }, { CursorConstants.MAX_ACCELERATION.toFloat() }, { 9 }, { u.cursorAcceleration.toFloat() },
                { if (it.roundToInt() == 0) tr(R.string.t_none) else "${it.roundToInt()}" }) { up(it) { s, v -> s.copy(cursorAcceleration = v.roundToInt()) } }
            number(tr(R.string.acceleration_starts_after), { GestureConstants.MIN_ACCELERATION_START.toFloat() }, { GestureConstants.MAX_ACCELERATION_START.toFloat() }, { 9 }, { u.cursorAccelerationStart.toFloat() }, ::ms100) {
                up(it) { s, v -> s.copy(cursorAccelerationStart = v.roundToInt().toLong()) } }
            number(tr(R.string.acceleration_lasts), { GestureConstants.MIN_ACCELERATION_DURATION.toFloat() }, { GestureConstants.MAX_ACCELERATION_DURATION.toFloat() }, { 9 }, { u.cursorAccelerationDuration.toFloat() }, ::ms100) {
                up(it) { s, v -> s.copy(cursorAccelerationDuration = v.roundToInt().toLong()) } }
            cat(tr(R.string.look))
            number(tr(R.string.size), { CursorConstants.MIN_SIZE.toFloat() }, { CursorConstants.MAX_SIZE.toFloat() }, { 8 }, { u.cursorSize.toFloat() }, { "${it.roundToInt()}" }) { up(it) { s, v -> s.copy(cursorSize = v.roundToInt()) } }
            row(tr(R.string.skin), { if (u.useCustomCursorIcon) tr(R.string.your_own_image_is_in_use) else PointerSkins.find(a, u.cursorSkin)?.name ?: tr(R.string.drawn_with_your_shape_and_colour) }) { a.open("skin") }
            choice(tr(R.string.shape), { listOf(CursorShape.ARROW to tr(R.string.arrow), CursorShape.CROSSHAIR to tr(R.string.crosshair), CursorShape.DOT to tr(R.string.dot), CursorShape.RING to tr(R.string.ring)) }, { u.cursorShape }, { u.cursorSkin.isEmpty() }) { up(it) { s, v -> s.copy(cursorShape = v) } }
            color(tr(R.string.colour), false, { u.standardCursorHex }, { u.cursorSkin.isEmpty() }) { up(it) { s, v -> s.copy(standardCursorHex = v) } }
            switch(tr(R.string.border_in_the_same_colour), tr(R.string.instead_of_black), { u.standardCursorMatchBorder }, { u.cursorSkin.isEmpty() }) { up(it) { s, v -> s.copy(standardCursorMatchBorder = v) } }
            switch(tr(R.string.smooth_corners), tr(R.string.round_the_corners_of_the_cursor), { u.roundedCursorCorners }, { u.cursorSkin.isEmpty() }) { up(it) { s, v -> s.copy(roundedCursorCorners = v) } }
            switch(tr(R.string.click_flash), tr(R.string.a_quick_ring_where_each_click_lands), { u.clickFlash }) { up(it) { s, v -> s.copy(clickFlash = v) } }
            number(tr(R.string.hide_when_idle), { 0f }, { 30f }, { 29 }, { u.cursorIdleHide.toFloat() }, { if (it.roundToInt() == 0) tr(R.string.never) else tr(R.string.after_s, it.roundToInt()) }) { up(it) { s, v -> s.copy(cursorIdleHide = v.roundToInt()) } }
            cat(tr(R.string.highlight_ring))
            switch(tr(R.string.highlight_ring), tr(R.string.a_soft_circle_around_the_cursor), { u.highlightRing }) { up(it) { s, v -> s.copy(highlightRing = v) } }
            color(tr(R.string.ring_colour), false, { u.highlightHex }, { u.highlightRing }) { up(it) { s, v -> s.copy(highlightHex = v) } }
            number(tr(R.string.ring_size), { 1f }, { 10f }, { 8 }, { u.highlightSize.toFloat() }, { "${it.roundToInt()}" }, { u.highlightRing }) { up(it) { s, v -> s.copy(highlightSize = v.roundToInt()) } }
            number(tr(R.string.ring_opacity), { 10f }, { 90f }, { 7 }, { u.highlightOpacity.toFloat() }, { "${it.roundToInt()}%" }, { u.highlightRing }) { up(it) { s, v -> s.copy(highlightOpacity = v.roundToInt()) } }
            switch(tr(R.string.only_while_moving), tr(R.string.the_ring_fades_when_the_cursor_stops), { u.highlightOnlyMoving }, { u.highlightRing }) { up(it) { s, v -> s.copy(highlightOnlyMoving = v) } }
            cat(tr(R.string.own_icons))
            switch(tr(R.string.own_cursor_icons), tr(R.string.use_an_image_or_gif_as_the), { u.useCustomCursorIcon }) { up(it) { s, v -> s.copy(useCustomCursorIcon = v) } }
            row(tr(R.string.cursor_icon), { iconState(u.cursorImagePath) }, { u.useCustomCursorIcon }) { a.open("icon_cursor") }
            row(tr(R.string.clickable_spot_icon), { if (u.checkClickable) iconState(u.clickableImagePath) else tr(R.string.needs_show_clickable_spots) }, { u.useCustomCursorIcon && u.checkClickable }) { a.open("icon_click") }
            row(tr(R.string.scroll_mode_icon), { if (toggles()) iconState(u.scrollToggleImagePath) else tr(R.string.only_when_one_set_of_keys_does) }, { u.useCustomCursorIcon && toggles() }) { a.open("icon_scroll") }
            cat(tr(R.string.clickable_spots))
            switch(tr(R.string.show_clickable_spots), tr(R.string.tries_to_show_whether_the_cursor_is), { u.checkClickable }) { up(it) { s, v -> s.copy(checkClickable = v) } }
            choice(tr(R.string.app_list), { listOf(AppListType.ALLOW_LIST to tr(R.string.only_in_the_selected_apps), AppListType.DENY_LIST to tr(R.string.everywhere_but_the_selected_apps)) }, { u.clickableListType }, { u.checkClickable }) { up(it) { s, v -> s.copy(clickableListType = v) } }
            apps(tr(R.string.select_apps), { if (u.clickableListType == AppListType.ALLOW_LIST) tr(R.string.show_in_these) else tr(R.string.not_in_these) }, { u.checkClickable }, { u.clickableApps }) { up(it) { s, v -> s.copy(clickableApps = v) } }
        }
        /** The page for ready-made pointers. */
        private fun skin() {
            val px = (32 * a.resources.displayMetrics.density).toInt()
            /** One of them, with its picture. */
            fun one(id: String, name: String, by: String, icon: android.graphics.drawable.Drawable?) {
                val p = add(Preference(a), name); p.icon = icon
                fresh += { p.summary = if (!u.useCustomCursorIcon && u.cursorSkin == id) tr(R.string.in_use) else by }
                p.setOnPreferenceClickListener { up(id) { s, v -> s.copy(cursorSkin = v, useCustomCursorIcon = false) }; true }
            }
            one("", tr(R.string.drawn), tr(R.string.your_own_shape_and_colour), android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            var from = ""
            for (s in PointerSkins.all(a)) {
                if (s.from != from) { from = s.from; cat(from) }
                one(s.id, s.name, s.by, PointerSkins.preview(a, s, px))
            }
        }
        /** Whether this way of steering has a scroll mode. */
        private fun toggles() = u.controlScheme == ControlScheme.DPAD_TOGGLE || u.controlScheme == ControlScheme.NUMPAD_TOGGLE
        /** Says whether the user set a picture. */
        private fun iconState(p: String?) = if (p.isNullOrEmpty()) tr(R.string.t_default) else tr(R.string.your_own_image)
        /** A time, rounded. */
        private fun ms100(v: Float) = tr(R.string.ms, (v / 100).roundToInt() * 100)

        /** The page for one picture. */
        private fun icon(which: String) {
            row(tr(R.string.choose_an_image), { tr(R.string.png_gif_jpg_bmp_or_webp_now, iconState(a.iconPath(u, which)).lowercase()) }) { a.pickIcon(which) }
            choice(tr(R.string.the_click_point_is), { listOf(IconAlignment.TOP_LEFT to tr(R.string.the_top_left_corner), IconAlignment.CENTER to tr(R.string.the_centre)) },
                { when (which) { "icon_cursor" -> u.cursorImageAlignment; "icon_click" -> u.clickableImageAlignment; else -> u.scrollToggleImageAlignment } }) { up(it) { s, v -> when (which) {
                    "icon_cursor" -> s.copy(cursorImageAlignment = v); "icon_click" -> s.copy(clickableImageAlignment = v); else -> s.copy(scrollToggleImageAlignment = v) } } }
            row(tr(R.string.back_to_the_default_icon), { null }, { !a.iconPath(u, which).isNullOrEmpty() }) { clearImage(a.iconPath(u, which)) { a.setIcon(which, null) } }
        }

        /** The page for the scroll keys. */
        private fun keys() {
            val all = { setOf(u.gridActivationKey, u.cursorActivationKey, u.scrollUpKey, u.scrollDownKey, u.scrollLeftKey, u.scrollRightKey) }
            key(tr(R.string.scroll_up), { u.scrollUpKey }, { all() - u.scrollUpKey }) { st.updateScrollUpKey(it) }
            key(tr(R.string.scroll_down), { u.scrollDownKey }, { all() - u.scrollDownKey }) { st.updateScrollDownKey(it) }
            key(tr(R.string.scroll_left), { u.scrollLeftKey }, { all() - u.scrollLeftKey }) { st.updateScrollLeftKey(it) }
            key(tr(R.string.scroll_right), { u.scrollRightKey }, { all() - u.scrollRightKey }) { st.updateScrollRightKey(it) }
            row(tr(R.string.reset), { tr(R.string.back_to_2_8_4_and_6) }) { st.resetScrollKeys() }
        }

        /** The page for the grid. */
        private fun grid() {
            activation({ u.gridActivationKey }, { u.cursorActivationKey }, { GRID_RESERVED_KEYS }) { st.updateGridActivationKey(it) }
            cat(tr(R.string.behaviour))
            number(tr(R.string.levels), { GridConstants.MIN_LEVELS.toFloat() }, { GridConstants.MAX_LEVELS.toFloat() }, { 1 }, { u.gridLevels.toFloat() },
                { getString(when (it.roundToInt()) { 2 -> R.string.settings_grid_levels_2; 3 -> R.string.settings_grid_levels_3; else -> R.string.settings_grid_levels_4 }) }) { up(it) { s, v -> s.copy(gridLevels = v.roundToInt()) } }
            switch(tr(R.string.keep_it_open), tr(R.string.the_grid_stays_after_the_last_pick), { u.persistOverlay }) { up(it) { s, v -> s.copy(persistOverlay = v) } }
            cat(tr(R.string.look))
            color(tr(R.string.background), true, { u.gridCursorBackgroundHex }) { up(it) { s, v -> s.copy(gridCursorBackgroundHex = v) } }
            switch(tr(R.string.keep_the_current_grid_clear), tr(R.string.no_background_inside_the_current_grid), { u.keepCurrentGridTransparent }) { up(it) { s, v -> s.copy(keepCurrentGridTransparent = v) } }
            choice(tr(R.string.lines), { listOf(GridLineVisibility.SHOW_ALL to tr(R.string.show), GridLineVisibility.FINAL_LEVEL_ONLY to tr(R.string.only_on_the_last_level), GridLineVisibility.HIDE_ALL to tr(R.string.hide)) }, { u.gridLineVisibility }) { up(it) { s, v -> s.copy(gridLineVisibility = v) } }
            color(tr(R.string.line_colour), true, { u.gridCursorLinesHex }) { up(it) { s, v -> s.copy(gridCursorLinesHex = v) } }
            number(tr(R.string.line_width), { GridConstants.GRID_LINE_MIN_WIDTH.toFloat() }, { GridConstants.GRID_LINE_MAX_WIDTH.toFloat() }, { 3 }, { u.gridCursorLineWidth.toFloat() }, { "${it.roundToInt()}" }) { up(it) { s, v -> s.copy(gridCursorLineWidth = v.roundToInt()) } }
            switch(tr(R.string.hide_numbers), tr(R.string.no_numbers_in_the_cells), { u.hideNumbers }) { up(it) { s, v -> s.copy(hideNumbers = v) } }
            color(tr(R.string.number_colour), true, { u.gridCursorNumbersHex }) { up(it) { s, v -> s.copy(gridCursorNumbersHex = v) } }
            number(tr(R.string.number_size), { GridConstants.GRID_MIN_FONT_SIZE.toFloat() }, { GridConstants.GRID_MAX_FONT_SIZE.toFloat() }, { 5 }, { u.gridCursorFontSize.toFloat() }, { "${it.roundToInt()}0%" }, { !u.hideNumbers }) { up(it) { s, v -> s.copy(gridCursorFontSize = v.roundToInt()) } }
        }

        /** The page for hiding the pointer. */
        private fun hide() {
            cat(tr(R.string.hide_it))
            switch(tr(R.string.while_typing), tr(R.string.hides_when_the_keyboard_opens_comes_back), { u.hideOnKeyboardOpen }) { up(it) { s, v -> s.copy(hideOnKeyboardOpen = v) } }
            switch(tr(R.string.on_the_lock_screen), tr(R.string.hides_when_the_phone_locks_comes_back), { u.hideOnLockScreen }) { up(it) { s, v -> s.copy(hideOnLockScreen = v) } }
            cat(tr(R.string.in_apps))
            choice(tr(R.string.app_list), { listOf(AppListType.ALLOW_LIST to tr(R.string.show_in_the_selected_apps_hide_elsewhere), AppListType.DENY_LIST to tr(R.string.hide_in_the_selected_apps_show_elsewhere)) }, { u.applicationListType }) { up(it) { s, v -> s.copy(applicationListType = v) } }
            apps(tr(R.string.select_apps), { if (u.applicationListType == AppListType.ALLOW_LIST) tr(R.string.show_in_these) else tr(R.string.hide_in_these) }, get = { u.autoHideApps }) { up(it) { s, v -> s.copy(autoHideApps = v) } }
        }

        /** The page for how gestures are made and shown. */
        private fun gesture() {
            choice(tr(R.string.style), { if (!u.enableShizukuIntegration && !inRom) listOf(GestureStyle.FIXED to tr(R.string.fixed_1), GestureStyle.FIXED_2 to tr(R.string.fixed_2), GestureStyle.INERTIA to tr(R.string.inertia))
                else listOf(GestureStyle.FIXED to tr(R.string.fixed), GestureStyle.INERTIA to tr(R.string.inertia)) }, { u.gestureStyle }) { up(it) { s, v -> s.copy(gestureStyle = v) } }
            switch(tr(R.string.show_gestures), tr(R.string.draw_scrolls_and_zooms_on_the_screen), { u.showGestureVisualization }) { up(it) { s, v -> s.copy(showGestureVisualization = v) } }
            number(tr(R.string.size_of_the_drawing), { GestureConstants.MIN_SIZE.toFloat() }, { GestureConstants.MAX_SIZE.toFloat() }, { 8 }, { u.visualSize.toFloat() }, { "${it.roundToInt()}" }, { u.showGestureVisualization }) { up(it) { s, v -> s.copy(visualSize = v.roundToInt()) } }
        }

        /** A part of the screen. */
        private fun pct(v: Float) = tr(R.string.of_the_screen, (v * 100).roundToInt())
        /** The page for scrolling. */
        private fun scroll() {
            val minD = GestureConstants.MIN_SCROLL_DURATION.toFloat(); val maxD = GestureConstants.MAX_SCROLL_DURATION.toFloat()
            val minM = GestureConstants.MIN_SCROLL_MULTIPLIER; val maxM = GestureConstants.MAX_SCROLL_MULTIPLIER
            val ms = { v: Float -> tr(R.string.ms, v.roundToInt()) }
            fun dSteps(lo: Float, hi: Float) = max(((hi - lo) / 100).roundToInt() - 1, 1)
            fun mSteps(lo: Float, hi: Float) = max(((hi - lo) / 0.1f).roundToInt() - 1, 1)
            switch(tr(R.string.natural_scrolling), tr(R.string.down_moves_the_page_not_the_view), { u.useNaturalScrolling }) { up(it) { s, v -> s.copy(useNaturalScrolling = v) } }
            number(tr(R.string.duration), { minD }, { maxD }, { 3 }, { u.scrollDuration.toFloat() }, ms) { up(it) { s, v -> s.copy(scrollDuration = v.roundToInt().toLong()) } }
            number(tr(R.string.distance), { minM }, { maxM }, { 8 }, { u.scrollMultiplier }, ::pct) { up(it) { s, v -> s.copy(scrollMultiplier = v) } }
            switch(tr(R.string.advanced_scrolling), tr(R.string.own_speeds_for_long_and_edge_scrolls), { u.useAdvancedScrolling }) { up(it) { s, v -> s.copy(useAdvancedScrolling = v) } }
            if (!u.useAdvancedScrolling) return
            cat(tr(R.string.while_holding_the_key))
            number(tr(R.string.duration), { minD }, { u.scrollDuration.toFloat() }, { dSteps(minD, u.scrollDuration.toFloat()) }, { u.continuousScrollDuration.toFloat() }, ms) { up(it) { s, v -> s.copy(continuousScrollDuration = v.roundToInt().toLong()) } }
            number(tr(R.string.distance), { u.scrollMultiplier }, { maxM }, { mSteps(u.scrollMultiplier, maxM) }, { u.continuousScrollMultiplier }, ::pct) { up(it) { s, v -> s.copy(continuousScrollMultiplier = v) } }
            number(tr(R.string.acceleration_starts_after), { GestureConstants.MIN_ACCELERATION_START.toFloat() }, { GestureConstants.MAX_MAX_ACCELERATION_START.toFloat() }, { 14 }, { u.continuousScrollAccelerationStart.toFloat() }, ::ms100) {
                up(it) { s, v -> s.copy(continuousScrollAccelerationStart = v.roundToInt().toLong()) } }
            number(tr(R.string.acceleration_lasts), { GestureConstants.MIN_ACCELERATION_DURATION.toFloat() }, { GestureConstants.MAX_MAX_ACCELERATION_DURATION.toFloat() }, { 14 }, { u.continuousScrollAccelerationDuration.toFloat() }, ::ms100) {
                up(it) { s, v -> s.copy(continuousScrollAccelerationDuration = v.roundToInt().toLong()) } }
            cat(tr(R.string.at_the_screen_edge))
            val edge = { u.cursorEdgeBehavior == ScreenEdgeBehavior.AUTO_SCROLL }
            number(tr(R.string.duration), { u.scrollDuration.toFloat() }, { maxD }, { dSteps(u.scrollDuration.toFloat(), maxD) }, { u.edgeScrollDuration.toFloat() }, ms, edge) { up(it) { s, v -> s.copy(edgeScrollDuration = v.roundToInt().toLong()) } }
            number(tr(R.string.distance), { minM }, { u.scrollMultiplier }, { mSteps(minM, u.scrollMultiplier) }, { u.edgeScrollMultiplier }, ::pct, edge) { up(it) { s, v -> s.copy(edgeScrollMultiplier = v) } }
        }

        /** The page for zooming. */
        private fun zoom() {
            number(tr(R.string.duration), { GestureConstants.MIN_ZOOM_DURATION.toFloat() }, { GestureConstants.MAX_ZOOM_DURATION.toFloat() }, { 3 }, { u.zoomDuration.toFloat() }, { tr(R.string.ms, it.roundToInt()) }) { up(it) { s, v -> s.copy(zoomDuration = v.roundToInt().toLong()) } }
            number(tr(R.string.distance), { GestureConstants.MIN_ZOOM_DISTANCE_FACTOR }, { GestureConstants.MAX_ZOOM_DISTANCE_FACTOR }, { 9 }, { u.zoomFactor }, { pct(it * 2) }) { up(it) { s, v -> s.copy(zoomFactor = v) } }
        }

        /** The page for developers. */
        private fun dev() {
            if (!inRom) {
                cat("Shizuku")
                switch("Shizuku", tr(R.string.needed_on_some_phones), { u.enableShizukuIntegration }, { !VersionUtil.belowVersion(Build.VERSION_CODES.O) },
                    tr(R.string.only_turn_this_on_if_gestures_do)) { st.updateEnableShizukuIntegration(it) }
                switch(tr(R.string.android_7_override), tr(R.string.no_shizuku_needed_but_clicks_only), { u.overrideAndroid7 }, { VersionUtil.belowVersion(Build.VERSION_CODES.O) }) { up(it) { s, v -> s.copy(overrideAndroid7 = v, enableShizukuIntegration = !v) } }
            }
            cat(tr(R.string.gestures))
            switch(tr(R.string.overlapping_gestures), tr(R.string.scrolls_and_zooms_may_overlap), { u.allowOverlappingGestures }) { up(it) { s, v -> s.copy(allowOverlappingGestures = v) } }
            if (!inRom) {
                switch(tr(R.string.smoother_gestures_without_shizuku), tr(R.string.only_for_android_8_to_10_if), { u.forceSmootherGestures }) { up(it) { s, v -> s.copy(forceSmootherGestures = v) } }
                if (u.forceSmootherGestures && Build.VERSION.SDK_INT !in Build.VERSION_CODES.O..Build.VERSION_CODES.Q) text(tr(R.string.not_recommended_on_this_phone))
            }
            cat(tr(R.string.screen))
            switch(tr(R.string.use_the_whole_screen), tr(R.string.also_over_a_navigation_bar), { u.usePhysicalSize }) { up(it) { s, v -> s.copy(usePhysicalSize = v) } }
            cat(tr(R.string.experimental))
            if (!inRom) switch(tr(R.string.turn_off_the_touchscreen), tr(R.string.except_while_a_key_is_pressed), { u.disableTouchscreen }, warn = tr(R.string.the_touchscreen_is_off_while_the_cursor)) { st.updateDisableTouchscreen(it) }
            switch(tr(R.string.ignore_the_number_keys), tr(R.string.they_only_turn_the_cursor_on), { u.ignoreNumpad }) { up(it) { s, v -> s.copy(ignoreNumpad = v) } }
            switch(tr(R.string.pass_keys_through), tr(R.string.apps_get_the_keys_too), { u.allowPassthrough }, warn = tr(R.string.every_key_press_also_goes_to_the)) { st.updateAllowPassthrough(it) }
        }

        /** The apps on the phone, read in the background. */
        private suspend fun loadInstalledApps(pm: PackageManager): List<Pair<String, String>> = withContext(Dispatchers.IO) {
            listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_HOME).flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
                .mapNotNull { it.activityInfo?.applicationInfo }.distinctBy { it.packageName }
                .map { it.packageName to pm.getApplicationLabel(it).toString() }.filter { it.second.isNotBlank() }.sortedBy { it.second.lowercase() }
        }
    }
}

private val NAMED get() = listOf("FFFFFF" to tr(R.string.white), "000000" to tr(R.string.black), "808080" to tr(R.string.grey), "B3263A" to tr(R.string.pony_red), "FF0000" to tr(R.string.red), "FFAA33" to tr(R.string.orange), "FFEB3B" to tr(R.string.yellow),
    "7ED321" to tr(R.string.green), "33B5E5" to tr(R.string.holo_blue), "2962FF" to tr(R.string.blue), "9C27B0" to tr(R.string.purple), "FF69B4" to tr(R.string.pink))
