// Runs before the page's own code, inside the Android app only. A WebView has no speech of its own, so these stand in
// for the browser's speech and listening and pass both to the phone (MainActivity.kt).
(function () {
  // ── Speaking ──
  var waiting = {}, seq = 0, onVoices = [];
  window.__ttsEvent = function (id, type) {
    var u = waiting[id]; if (!u) return;
    if (type === 'start') { if (u.onstart) u.onstart({}); return; }
    delete waiting[id];
    if (type === 'error') { if (u.onerror) u.onerror({ error: 'synthesis-failed' }); }
    else if (u.onend) u.onend({});
  };
  window.__voicesChanged = function () { onVoices.forEach(function (f) { f(); }); };
  window.SpeechSynthesisUtterance = function (text) {
    this.text = text || ''; this.lang = 'pl-PL'; this.rate = 1; this.pitch = 1; this.voice = null;
    this.onstart = null; this.onend = null; this.onerror = null;
  };
  var synth = {
    speak: function (u) {
      var id = 'u' + (seq++); waiting[id] = u;
      try { AndroidTTS.speak(id, String(u.text), String(u.lang), Number(u.rate) || 1, Number(u.pitch) || 1); }
      catch (e) { setTimeout(function () { window.__ttsEvent(id, 'error'); }, 10); }
    },
    cancel: function () { waiting = {}; try { AndroidTTS.stop(); } catch (e) {} },
    get speaking() { return Object.keys(waiting).length > 0; },
    pause: function () {}, resume: function () {},
    getVoices: function () {
      try { return AndroidTTS.hasPolish() ? [{ lang: 'pl-PL', name: "The phone's Polish voice", voiceURI: 'phone-pl', localService: true }] : []; }
      catch (e) { return []; }
    },
    addEventListener: function (type, f) { if (type === 'voiceschanged') onVoices.push(f); },
    removeEventListener: function (type, f) { onVoices = onVoices.filter(function (g) { return g !== f; }); }
  };
  Object.defineProperty(window, 'speechSynthesis', { value: synth, configurable: true });

  // ── Listening: the phone's speech service listens while the page stays in view, and gives back what it heard ──
  var listening = null;
  window.__heard = function (list) {
    var r = listening; listening = null; if (!r) return;
    if (list && list.length && r.onresult) {
      var result = [{ transcript: list[0] }]; result.isFinal = true;
      r.onresult({ resultIndex: 0, results: [result] });
    }
    if (r.onend) r.onend();
  };
  window.__notHeard = function (why) {
    var r = listening; listening = null; if (!r) return;
    if (r.onerror) r.onerror({ error: why });
    if (r.onend) r.onend();
  };
  window.SpeechRecognition = function () {};
  window.SpeechRecognition.prototype.start = function () {
    if (listening) window.__heard([]);
    listening = this; if (this.onstart) this.onstart();
    AndroidSpeech.listen();
  };
  window.SpeechRecognition.prototype.stop = function () { if (listening === this) try { AndroidSpeech.stop(); } catch (e) {} };
})();
