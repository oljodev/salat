package no.jodal.salat

/** En bro som later som den er iOS, for testene. Det finnes bare én, siden butikkene i appene er singletons. */
internal object FakeBridge : NativeBridge {
    private val storage = mutableMapOf<String, String>()
    var startedWith: String? = null
    var rolledWith: String? = null
    val liveToolResults = mutableListOf<String>()
    var liveSearchDisabled = false

    /** Om [applyRiseSchedule] svarer med en gang, eller aldri. */
    var answersRise = false
    var sttSentWith: String? = null
    val openRouterGets = mutableListOf<String>()
    var chatSentWith: String? = null
    var chatCancelled = false
    var chatListener: ChatListener? = null
    var sttListener: SttListener? = null
    var speechListener: SpeechListener? = null

    /** Det Kompis har bedt Swift om for en samtale med OpenRouter, f.eks. `speak s0` eller `record`. */
    val pipelineCalls = mutableListOf<String>()
    var sttStopConfig: String? = null
    var sttResendConfig: String? = null
    val speechBodies = mutableMapOf<String, String>()
    val ttsCalls = mutableListOf<String>()
    var ttsSentWith: String? = null

    /** Svaret [openRouterGet] gir, eller `null` for å aldri svare. */
    var openRouterResult: Pair<String?, String?>? = null

    /** Det Ekko har bedt Swift om, f.eks. `play clip1 from 2.0` eller `pause`. */
    val ekkoCalls = mutableListOf<String>()

    override fun signingExpiresAtMillis(): Long? = null
    override fun scheduleExpiryReminder() = Unit
    override fun sendTestNotification(delaySeconds: Int) = Unit
    override fun scheduleTestAlarm(delaySeconds: Int, snoozeMinutes: Int, onResult: (String?) -> Unit) = Unit
    override fun loadText(key: String): String? = storage[key]
    override fun saveText(key: String, value: String) {
        storage[key] = value
    }
    override fun loadSecret(key: String): String? = storage["secret.$key"]
    override fun saveSecret(key: String, value: String) {
        storage["secret.$key"] = value
    }
    override fun applyRiseSchedule(planJson: String, onResult: (String?) -> Unit) {
        if (answersRise) onResult(null)
    }
    override fun previewSound(sound: String) = Unit
    override fun stopSoundPreview() = Unit
    override fun startLiveSession(configJson: String, listener: LiveListener) {
        startedWith = configJson
    }
    override fun stopLiveSession() = Unit
    override fun setLiveMuted(muted: Boolean) = Unit
    override fun rollLiveSession(historyJson: String) {
        rolledWith = historyJson
    }
    override fun sendLiveToolResults(resultsJson: String) {
        liveToolResults += resultsJson
    }
    override fun disableLiveSearch() {
        liveSearchDisabled = true
    }
    override fun kompisSttOpen(listener: SttListener) {
        sttListener = listener
    }
    override fun kompisSttStartRecording() {
        pipelineCalls += "record"
    }
    override fun kompisSttStopRecording(configJson: String) {
        sttSentWith = configJson
        sttStopConfig = configJson
        pipelineCalls += "send"
    }
    override fun kompisSttClose() = Unit
    override fun kompisConversationClose() {
        pipelineCalls += "mic closed"
    }
    override fun kompisSttResend(configJson: String) {
        sttResendConfig = configJson
        pipelineCalls += "resend"
    }
    override fun kompisConversationOpen(listener: SttListener) {
        sttListener = listener
        pipelineCalls += "mic opened"
    }
    override fun speechStart(sampleRate: Int, listener: SpeechListener) {
        speechListener = listener
        pipelineCalls += "speech start $sampleRate"
    }
    override fun speechEnqueue(id: String, apiKey: String, bodyJson: String) {
        speechBodies[id] = bodyJson
        pipelineCalls += "speak $id"
    }
    override fun speechFinish() {
        pipelineCalls += "finish"
    }
    override fun speechStop() {
        pipelineCalls += "speech stop"
    }
    override fun openRouterWarmUp() = Unit
    override fun openRouterChat(apiKey: String, bodyJson: String, listener: ChatListener) {
        chatSentWith = bodyJson
        chatListener = listener
    }
    override fun openRouterCancelChat() {
        chatCancelled = true
    }
    override fun ttsSpeak(id: String, apiKey: String, bodyJson: String, sampleRate: Int, callAudio: Boolean, listener: TtsListener) {
        ttsCalls += "speak $id $sampleRate $callAudio"
        ttsSentWith = bodyJson
    }
    override fun ttsReplay(id: String, callAudio: Boolean, listener: TtsListener) {
        ttsCalls += "replay $id"
    }
    override fun ttsStop() {
        ttsCalls += "stop"
    }
    override fun ttsClose() {
        ttsCalls += "close"
    }
    override fun openRouterGet(path: String, apiKey: String, onResult: (body: String?, error: String?) -> Unit) {
        openRouterGets += path
        openRouterResult?.let { (body, error) -> onResult(body, error) }
    }

    override fun ekkoImportYouTube(clipId: String, videoId: String, listener: EkkoImportListener) {
        ekkoCalls += "youtube $videoId"
    }
    override fun ekkoImportWeb(clipId: String, url: String, listener: EkkoImportListener) {
        ekkoCalls += "web $url"
    }
    override fun ekkoImportX(clipId: String, apiUrl: String, listener: EkkoImportListener) {
        ekkoCalls += "x $apiUrl"
    }
    override fun ekkoImportFile(clipId: String, fromPhotos: Boolean, listener: EkkoImportListener) {
        ekkoCalls += if (fromPhotos) "photos" else "files"
    }
    override fun ekkoCancelImport() {
        ekkoCalls += "cancel"
    }
    override fun ekkoDeleteAudio(clipId: String) {
        ekkoCalls += "delete $clipId"
    }
    override fun ekkoPasteboardText(): String? = null
    override fun ekkoPlay(
        clipId: String,
        startSeconds: Double,
        endSeconds: Double,
        fromSeconds: Double,
        title: String,
        artist: String,
        lockScreen: Boolean,
        listener: EkkoPlayerListener,
    ) {
        ekkoCalls += "play $clipId from $fromSeconds"
    }
    override fun ekkoPause() {
        ekkoCalls += "pause"
    }
    override fun ekkoResume() {
        ekkoCalls += "resume"
    }
    override fun ekkoSeek(seconds: Double) {
        ekkoCalls += "seek $seconds"
    }
    override fun ekkoStop() {
        ekkoCalls += "stop"
    }
    override fun ekkoSetVolume(volume: Float) {
        ekkoCalls += "volume $volume"
    }

    /** Det widgetene sist fikk, per navn. */
    val widgetData = mutableMapOf<String, String>()

    override fun saveWidgetData(name: String, json: String) {
        widgetData[name] = json
    }

    override fun haptic(kind: String) = Unit

    val openedUrls = mutableListOf<String>()

    override fun openUrl(url: String) {
        openedUrls += url
    }

    var bremsNotices: String? = null

    override fun bremsNotify(noticesJson: String) {
        bremsNotices = noticesJson
    }

    var lifeNotices: String? = null

    override fun lifeNotify(noticesJson: String) {
        lifeNotices = noticesJson
    }

    var kursNotices: String? = null

    override fun kursNotify(noticesJson: String) {
        kursNotices = noticesJson
    }
}
