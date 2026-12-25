package com.example.ui.studio

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ar.AiIdeaOutcome
import com.example.ar.AiShapeRecognizer
import com.example.ar.AiSketchOutcome
import com.example.ar.AnimationEngine
import com.example.ar.AppMode
import com.example.ar.ArAtmosphere
import com.example.ar.ArabicSpeechManager
import com.example.ar.BrushStyle
import com.example.ar.ChallengeTemplate
import com.example.ar.DrawPoint
import com.example.ar.DrawingEngine
import com.example.ar.EnvironmentState
import com.example.ar.HandGesture
import com.example.ar.HandTrackingState
import com.example.ar.LivingObject
import com.example.ar.MediaExportManager
import com.example.ar.ObjectRenderStyle
import com.example.ar.Particle
import com.example.ar.RecognizedShape
import com.example.ar.ShapeRecognizer
import com.example.ar.SoundManager
import com.example.ar.StrokePath
import com.example.ar.SurfaceDetector
import com.example.ar.SurfaceState
import com.example.core.AppConstants
import com.example.data.AppDatabase
import com.example.data.DrawingEntity
import com.example.data.DrawingRepository
import com.example.data.SettingsDataStore
import com.example.data.UserSettings
import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.hypot

data class StudioUiState(
    val mode: AppMode = AppMode.FREE,
    val strokes: List<StrokePath> = emptyList(),
    val activeStroke: StrokePath? = null,
    val redoStack: List<StrokePath> = emptyList(),
    val selectedColor: Color = AppConstants.NEON_COLORS.first(),
    val brushStyle: BrushStyle = BrushStyle.NEON,
    val penThickness: Float = 11f,
    val activeGesture: HandGesture = HandGesture.DRAW,
    val handState: HandTrackingState = HandTrackingState(),
    val environmentState: EnvironmentState = EnvironmentState(),
    val preferredRenderStyle: ObjectRenderStyle = ObjectRenderStyle.EXTRUDED_3D,
    val cursorPosition: Offset? = null,
    val livingObject: LivingObject? = null,
    val companions: List<LivingObject> = emptyList(),
    val atmosphere: ArAtmosphere = ArAtmosphere.STARS,
    val particles: List<Particle> = emptyList(),
    val challengeIndex: Int = 0,
    val lastChallengeScore: Int? = null,
    val kidsCountdownSec: Int? = null,
    val isRecording: Boolean = false,
    val recordingSeconds: Int = 0,
    val isSaving: Boolean = false,
    val lastSavedFile: File? = null,
    val toastMessage: String? = null,
    val canvasWidth: Float = 1080f,
    val canvasHeight: Float = 1920f,
    val showColorSheet: Boolean = false,
    val showBrushSheet: Boolean = false,
    val showShareSheet: Boolean = false,
    val showChallengePicker: Boolean = false,
    val useFrontCamera: Boolean = false,
    val isSharingApk: Boolean = false,
    val isAnalyzingAi: Boolean = false,
    val isLoadingAiIdea: Boolean = false,
    val aiErrorMessage: String? = null,
    val aiSuggestedIdea: String? = null,
) {
    val currentChallenge: ChallengeTemplate
        get() = ShapeRecognizer.challengeTemplates[challengeIndex % ShapeRecognizer.challengeTemplates.size]
    val canUndo: Boolean get() = strokes.isNotEmpty() || livingObject != null
    val canRedo: Boolean get() = redoStack.isNotEmpty() && livingObject == null
    val hasDrawing: Boolean get() = strokes.isNotEmpty() || activeStroke != null
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val repository = DrawingRepository(database.drawingDao())
    private val settingsStore = SettingsDataStore(appContext)
    val surfaceDetector = SurfaceDetector(appContext)
    val soundManager = SoundManager(appContext)
    val speechManager = ArabicSpeechManager(appContext)

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val surfaceState: StateFlow<SurfaceState> = surfaceDetector.state

    val galleryItems: StateFlow<List<DrawingEntity>> = repository.allDrawings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var strokeIdCounter = 1L
    private var friendIdCounter = 1L
    private var recordingJob: Job? = null
    private var kidsAutoTransformJob: Job? = null
    private var lastFrameGestureClearMs = 0L
    private var lastPinchTransformMs = 0L
    private var lastObstacleToastMs = 0L
    private var lastFriendBumpMs = 0L
    private var atmosphereSpawnAccum = 0f

    init {
        surfaceDetector.onShakeDetected = {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                triggerShakeParty()
            }
        }
        surfaceDetector.start()
        viewModelScope.launch {
            settings.collect { s ->
                soundManager.soundEnabled = s.soundEnabled
                soundManager.vibrationEnabled = s.vibrationEnabled
                speechManager.voiceEnabled = s.voiceEnabled
            }
        }
    }

    fun onEnvironmentUpdate(env: EnvironmentState) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            _uiState.update { it.copy(environmentState = env) }
        }
    }

    fun updateCanvasSize(width: Float, height: Float) {
        if (width > 10f && height > 10f) {
            _uiState.update { it.copy(canvasWidth = width, canvasHeight = height) }
        }
    }

    fun setMode(mode: AppMode) {
        soundManager.playClickPop()
        kidsAutoTransformJob?.cancel()
        _uiState.update {
            it.copy(
                mode = mode,
                kidsCountdownSec = null,
                lastChallengeScore = null,
                penThickness = if (mode == AppMode.KIDS) 18f else it.penThickness,
                selectedColor = if (mode == AppMode.KIDS && it.selectedColor !in AppConstants.KIDS_COLORS) {
                    AppConstants.KIDS_COLORS.first()
                } else it.selectedColor,
            )
        }
    }

    fun cycleMode() {
        val next = when (_uiState.value.mode) {
            AppMode.FREE -> AppMode.CHALLENGE
            AppMode.CHALLENGE -> AppMode.KIDS
            AppMode.KIDS -> AppMode.FREE
        }
        setMode(next)
    }

    fun nextChallenge() {
        soundManager.playClickPop()
        selectChallenge((_uiState.value.challengeIndex + 1) % ShapeRecognizer.challengeTemplates.size)
    }

    fun selectChallenge(index: Int) {
        soundManager.playClickPop()
        _uiState.update {
            it.copy(
                challengeIndex = index.coerceIn(0, ShapeRecognizer.challengeTemplates.lastIndex),
                strokes = emptyList(),
                activeStroke = null,
                redoStack = emptyList(),
                livingObject = null,
                lastChallengeScore = null,
                showChallengePicker = false,
            )
        }
    }

    fun toggleChallengePicker(show: Boolean) {
        _uiState.update { it.copy(showChallengePicker = show) }
    }

    fun toggleCameraFacing() {
        soundManager.playClickPop()
        _uiState.update {
            val nextFront = !it.useFrontCamera
            it.copy(
                useFrontCamera = nextFront,
                toastMessage = appContext.getString(
                    if (nextFront) R.string.msg_camera_switched_front else R.string.msg_camera_switched_back,
                ),
            )
        }
    }

    fun setGesture(gesture: HandGesture) {
        soundManager.playClickPop()
        when (gesture) {
            HandGesture.CLEAR -> {
                clearCanvas(fromFist = true)
                _uiState.update { it.copy(activeGesture = HandGesture.DRAW) }
            }
            HandGesture.PINCH -> {
                _uiState.update { it.copy(activeGesture = gesture) }
                transformDrawingToAlive()
            }
            HandGesture.ERASE -> {
                _uiState.update { it.copy(activeGesture = gesture) }
                showToast(appContext.getString(R.string.msg_erase_mode))
            }
            HandGesture.PAUSE -> {
                _uiState.update { it.copy(activeGesture = gesture, activeStroke = null) }
                showToast(appContext.getString(R.string.msg_paused))
            }
            HandGesture.DRAW -> {
                _uiState.update { it.copy(activeGesture = gesture) }
            }
        }
    }

    fun onHandTrackingUpdate(update: HandTrackingState) {
        // تحويل تحديثات CameraX / MediaPipe الخلفية إلى الخيط الرئيسي لمنع تعارض الحالات (Thread Safety)
        viewModelScope.launch(Dispatchers.Main.immediate) {
            val state = _uiState.value
            val norm = update.cursorNormalized
            val mappedOffset = norm?.let {
                Offset(it.x * state.canvasWidth, it.y * state.canvasHeight)
            }
            val handPresent = !update.usingMediaPipe || update.landmarksNormalized.isNotEmpty()
            _uiState.update {
                it.copy(
                    handState = update,
                    cursorPosition = if (handPresent) (mappedOffset ?: it.cursorPosition) else null,
                )
            }
            if (!settings.value.handTrackingEnabled || state.livingObject != null) {
                return@launch
            }
            if (!handPresent || mappedOffset == null) {
                if (state.activeStroke != null) endStroke()
                return@launch
            }

            if (update.usingMediaPipe) {
                // تحكم تلقائي كامل عبر إيماءات الذكاء الاصطناعي (21 مفصلاً)
                when (update.detectedGesture) {
                    HandGesture.CLEAR -> {
                        val now = System.currentTimeMillis()
                        if (now - lastFrameGestureClearMs > 3000L && state.hasDrawing) {
                            lastFrameGestureClearMs = now
                            clearCanvas(fromFist = true)
                        }
                    }
                    HandGesture.PINCH -> {
                        if (state.activeStroke != null) endStroke()
                        val now = System.currentTimeMillis()
                        if (now - lastPinchTransformMs > 2500L && state.hasDrawing) {
                            lastPinchTransformMs = now
                            transformDrawingToAlive()
                        }
                    }
                    HandGesture.ERASE -> {
                        if (state.activeStroke != null) endStroke()
                        if (state.activeGesture != HandGesture.ERASE) {
                            _uiState.update { it.copy(activeGesture = HandGesture.ERASE) }
                        }
                        eraseAt(mappedOffset)
                    }
                    HandGesture.DRAW -> {
                        if (state.activeGesture != HandGesture.DRAW) {
                            _uiState.update { it.copy(activeGesture = HandGesture.DRAW) }
                        }
                        if (state.activeStroke == null) {
                            startStroke(mappedOffset)
                        } else {
                            continueStroke(mappedOffset)
                        }
                    }
                    HandGesture.PAUSE -> {
                        if (state.activeStroke != null) endStroke()
                        if (state.activeGesture != HandGesture.PAUSE) {
                            _uiState.update { it.copy(activeGesture = HandGesture.PAUSE) }
                        }
                    }
                }
                return@launch
            }

            // المسار الاحتياطي: احترام وضع الإيماءة المختار يدوياً
            when {
                update.detectedGesture == HandGesture.CLEAR -> {
                    val now = System.currentTimeMillis()
                    if (now - lastFrameGestureClearMs > 3000L && state.hasDrawing) {
                        lastFrameGestureClearMs = now
                        clearCanvas(fromFist = true)
                    }
                }
                state.activeGesture == HandGesture.PAUSE -> {
                    if (state.activeStroke != null) endStroke()
                }
                state.activeGesture == HandGesture.ERASE -> {
                    if (update.detectedGesture == HandGesture.DRAW) {
                        eraseAt(mappedOffset)
                    }
                }
                update.detectedGesture == HandGesture.DRAW && update.confidence >= 0.45f -> {
                    if (state.activeStroke == null) {
                        startStroke(mappedOffset)
                    } else {
                        continueStroke(mappedOffset)
                    }
                }
                update.detectedGesture == HandGesture.PAUSE -> {
                    if (state.activeStroke != null) endStroke()
                }
            }
        }
    }

    fun toggleHandTracking() {
        soundManager.playClickPop()
        val next = !settings.value.handTrackingEnabled
        setHandTrackingEnabled(next)
        if (!next) {
            if (_uiState.value.activeStroke != null) {
                endStroke()
            }
            _uiState.update {
                it.copy(
                    handState = HandTrackingState(),
                    cursorPosition = null,
                    activeGesture = HandGesture.DRAW,
                )
            }
        }
        showToast(
            appContext.getString(
                if (next) R.string.hand_tracking_on else R.string.hand_tracking_off,
            ),
        )
    }

    fun startStroke(pos: Offset) {
        kidsAutoTransformJob?.cancel()
        val state = _uiState.value
        _uiState.update { it.copy(cursorPosition = pos, kidsCountdownSec = null) }

        if (state.activeGesture == HandGesture.PAUSE) return
        if (state.activeGesture == HandGesture.ERASE) {
            eraseAt(pos)
            return
        }
        if (state.livingObject != null) return

        val firstPt = DrawPoint(pos.x, pos.y)
        val stroke = StrokePath(
            id = strokeIdCounter++,
            points = listOf(firstPt),
            color = state.selectedColor,
            thickness = state.penThickness,
            style = state.brushStyle,
            glowIntensity = settings.value.glowIntensity,
        )
        _uiState.update {
            it.copy(activeStroke = stroke, redoStack = emptyList())
        }
    }

    fun continueStroke(pos: Offset) {
        val state = _uiState.value
        _uiState.update { it.copy(cursorPosition = pos) }

        if (state.activeGesture == HandGesture.PAUSE) return
        if (state.activeGesture == HandGesture.ERASE) {
            eraseAt(pos)
            return
        }
        val active = state.activeStroke ?: return
        val last = active.points.lastOrNull()
        val smoothed = DrawingEngine.smoothPoint(last, pos.x, pos.y)
        if (!DrawingEngine.shouldAppendPoint(last, smoothed.x, smoothed.y)) return

        soundManager.playDrawShimmer()
        _uiState.update {
            it.copy(activeStroke = active.copy(points = active.points + smoothed))
        }
    }

    fun endStroke() {
        val state = _uiState.value
        val active = state.activeStroke ?: return
        val updatedStrokes = if (active.points.size >= 2) {
            state.strokes + active
        } else {
            state.strokes
        }
        _uiState.update {
            it.copy(
                strokes = updatedStrokes,
                activeStroke = null,
            )
        }
        if (state.mode == AppMode.KIDS && updatedStrokes.isNotEmpty() && state.livingObject == null) {
            scheduleKidsAutoTransform()
        }
    }

    private fun scheduleKidsAutoTransform() {
        kidsAutoTransformJob?.cancel()
        kidsAutoTransformJob = viewModelScope.launch {
            for (sec in 3 downTo 1) {
                _uiState.update { it.copy(kidsCountdownSec = sec) }
                delay(900L)
            }
            _uiState.update { it.copy(kidsCountdownSec = null) }
            if (_uiState.value.strokes.isNotEmpty() && _uiState.value.livingObject == null) {
                transformDrawingToAlive()
            }
        }
    }

    private fun eraseAt(pos: Offset) {
        val state = _uiState.value
        val filtered = DrawingEngine.eraseNear(state.strokes, pos.x, pos.y, radius = 50f)
        if (filtered.size != state.strokes.size) {
            soundManager.vibrateLight()
            _uiState.update { it.copy(strokes = filtered) }
        }
    }

    fun undo() {
        soundManager.playClickPop()
        val state = _uiState.value
        // إذا كان الكائن الحي معروضاً، نعود أولاً لتعديل الرسمة الأصلية بدلاً من حذف خط غير مرئي
        if (state.livingObject != null) {
            returnToEditDrawing()
            return
        }
        _uiState.update { current ->
            if (current.strokes.isEmpty()) current
            else {
                val removed = current.strokes.last()
                current.copy(
                    strokes = current.strokes.dropLast(1),
                    redoStack = current.redoStack + removed,
                )
            }
        }
    }

    fun returnToEditDrawing() {
        soundManager.playClickPop()
        _uiState.update {
            it.copy(
                livingObject = null,
                lastChallengeScore = null,
                activeGesture = HandGesture.DRAW,
                toastMessage = appContext.getString(R.string.msg_returned_to_edit),
            )
        }
    }

    fun redo() {
        soundManager.playClickPop()
        _uiState.update { state ->
            if (state.redoStack.isEmpty()) state
            else {
                val restored = state.redoStack.last()
                state.copy(
                    strokes = state.strokes + restored,
                    redoStack = state.redoStack.dropLast(1),
                )
            }
        }
    }

    fun clearCanvas(fromFist: Boolean = false) {
        kidsAutoTransformJob?.cancel()
        soundManager.vibrateLight()
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                activeStroke = null,
                redoStack = emptyList(),
                livingObject = null,
                companions = emptyList(),
                particles = emptyList(),
                kidsCountdownSec = null,
                lastChallengeScore = null,
                toastMessage = appContext.getString(
                    if (fromFist) R.string.msg_canvas_reset else R.string.msg_cleared,
                ),
            )
        }
    }

    fun drawMore() {
        soundManager.playClickPop()
        kidsAutoTransformJob?.cancel()
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                activeStroke = null,
                livingObject = null,
                companions = emptyList(),
                lastChallengeScore = null,
                aiErrorMessage = null,
                activeGesture = HandGesture.DRAW,
            )
        }
    }

    fun dismissAiIdea() {
        _uiState.update { it.copy(aiSuggestedIdea = null) }
    }

    fun suggestAiChallengeIdea() {
        if (_uiState.value.isLoadingAiIdea) return
        soundManager.playClickPop()
        _uiState.update { it.copy(isLoadingAiIdea = true, aiErrorMessage = null) }
        viewModelScope.launch {
            when (val outcome = AiShapeRecognizer.suggestCreativeIdea()) {
                is AiIdeaOutcome.Success -> {
                    soundManager.playFlowerChime()
                    _uiState.update {
                        it.copy(
                            isLoadingAiIdea = false,
                            aiSuggestedIdea = outcome.ideaArabic,
                            showChallengePicker = false,
                            toastMessage = appContext.getString(R.string.ai_idea_prefix, outcome.ideaArabic),
                        )
                    }
                    if (settings.value.voiceEnabled) {
                        speechManager.speakText(outcome.ideaArabic)
                    }
                }
                is AiIdeaOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAiIdea = false,
                            aiErrorMessage = outcome.message,
                            toastMessage = outcome.message,
                        )
                    }
                }
            }
        }
    }

    fun addCompanionFriend() {
        val current = _uiState.value.livingObject ?: return
        val existing = _uiState.value.companions
        if (existing.size >= 2) {
            showToast(appContext.getString(R.string.msg_friends_max))
            return
        }
        soundManager.playClickPop()
        kidsAutoTransformJob?.cancel()
        _uiState.update {
            it.copy(
                companions = it.companions + current.copy(greetingTimer = 0f),
                livingObject = null,
                strokes = emptyList(),
                activeStroke = null,
                redoStack = emptyList(),
                lastChallengeScore = null,
                activeGesture = HandGesture.DRAW,
                toastMessage = appContext.getString(R.string.msg_friend_added),
            )
        }
    }

    fun cycleAtmosphere() {
        soundManager.playClickPop()
        val entries = ArAtmosphere.entries
        _uiState.update { state ->
            val nextIdx = (entries.indexOf(state.atmosphere) + 1) % entries.size
            state.copy(atmosphere = entries[nextIdx])
        }
    }

    fun doTrickSpin() {
        val obj = _uiState.value.livingObject ?: return
        soundManager.playFlowerChime()
        soundManager.vibrateLight()
        val burst = AnimationEngine.spawnTransformBurst(obj.x, obj.y - obj.jumpHeight, Color(0xFFFFD60A)).take(20)
        _uiState.update {
            it.copy(
                livingObject = obj.copy(
                    spinTimer = 0.85f,
                    jumpVelocity = 510f,
                    boostTimer = 0.9f,
                ),
                particles = (it.particles + burst).takeLast(160),
            )
        }
    }

    fun triggerShakeParty() {
        val state = _uiState.value
        if (state.livingObject == null && state.companions.isEmpty()) return
        soundManager.playCelebrationFanfare()
        val w = state.canvasWidth
        val h = state.canvasHeight
        val burst = AnimationEngine.spawnTransformBurst(w * 0.5f, h * 0.48f, Color(0xFFFF2E93)).take(36)
        viewModelScope.launch {
            settingsStore.addStars(5)
        }
        if (settings.value.voiceEnabled) {
            speechManager.speakText("ياااي! حفلة قفز سحرية!")
        }
        _uiState.update { current ->
            current.copy(
                livingObject = current.livingObject?.copy(
                    jumpVelocity = 560f,
                    spinTimer = 0.85f,
                    greetingTimer = 2.6f,
                    boostTimer = 1.4f,
                ),
                companions = current.companions.map { c ->
                    c.copy(jumpVelocity = 520f, spinTimer = 0.85f, boostTimer = 1.2f)
                },
                particles = (current.particles + burst).takeLast(180),
                toastMessage = appContext.getString(R.string.msg_shake_party),
            )
        }
    }

    fun selectColor(color: Color) {
        soundManager.playClickPop()
        _uiState.update { it.copy(selectedColor = color) }
    }

    fun selectBrushStyle(style: BrushStyle) {
        soundManager.playClickPop()
        _uiState.update { it.copy(brushStyle = style) }
    }

    fun setPenThickness(thickness: Float) {
        _uiState.update { it.copy(penThickness = thickness.coerceIn(5f, 34f)) }
    }

    fun toggleColorSheet(show: Boolean) {
        _uiState.update { it.copy(showColorSheet = show, showBrushSheet = false, showShareSheet = false) }
    }

    fun toggleBrushSheet(show: Boolean) {
        _uiState.update { it.copy(showBrushSheet = show, showColorSheet = false, showShareSheet = false) }
    }

    fun toggleShareSheet(show: Boolean) {
        _uiState.update { it.copy(showShareSheet = show, showColorSheet = false, showBrushSheet = false) }
    }

    /**
     * الميزة المبهرة: تحويل الرسم إلى كائن كرتوني حي يتحرك فوق السطح بفيزياء ومؤثرات صوتية!
     */
    fun transformDrawingToAlive() {
        kidsAutoTransformJob?.cancel()
        val state = _uiState.value
        if (state.isAnalyzingAi) return
        val strokes = state.strokes
        if (strokes.isEmpty()) {
            showToast(appContext.getString(R.string.msg_draw_first))
            return
        }

        if (state.mode == AppMode.CHALLENGE) {
            val recognition = com.example.ar.ShapeRecognitionResult(
                shape = state.currentChallenge.shape,
                confidence = 0.96f,
                isFromAi = false,
            )
            val accuracy = DrawingEngine.computeChallengeAccuracy(
                strokes = strokes,
                template = state.currentChallenge,
                canvasWidth = state.canvasWidth,
                canvasHeight = state.canvasHeight,
            )
            spawnLivingObject(strokes = strokes, recognition = recognition, accuracy = accuracy, aiErrorNote = null)
            return
        }

        // وضع الرسم الحر والأطفال: تحليل الرسمة بالذكاء الاصطناعي الحقيقي عبر Gemini (Firebase AI Logic)
        soundManager.playClickPop()
        _uiState.update { it.copy(isAnalyzingAi = true, aiErrorMessage = null) }
        viewModelScope.launch {
            when (val outcome = AiShapeRecognizer.recognizeSketch(strokes)) {
                is AiSketchOutcome.Success -> {
                    _uiState.update { it.copy(isAnalyzingAi = false, aiErrorMessage = null) }
                    spawnLivingObject(
                        strokes = strokes,
                        recognition = outcome.result,
                        accuracy = null,
                        aiErrorNote = null,
                    )
                }
                is AiSketchOutcome.Error -> {
                    // إظهار سبب الخطأ بشفافية تامة وعدم ادعاء أن التحليل المحلي قادم من الذكاء الاصطناعي
                    val fallback = ShapeRecognizer.recognizeDetailed(strokes)
                    _uiState.update { it.copy(isAnalyzingAi = false, aiErrorMessage = outcome.message) }
                    spawnLivingObject(
                        strokes = strokes,
                        recognition = fallback,
                        accuracy = null,
                        aiErrorNote = outcome.message,
                    )
                }
            }
        }
    }

    private fun spawnLivingObject(
        strokes: List<StrokePath>,
        recognition: com.example.ar.ShapeRecognitionResult,
        accuracy: Int?,
        aiErrorNote: String?,
    ) {
        val state = _uiState.value
        val recognized = recognition.shape

        val allPts = strokes.flatMap { it.points }
        val centerX = if (allPts.isNotEmpty()) allPts.map { it.x }.average().toFloat() else state.canvasWidth * 0.5f
        val centerY = if (allPts.isNotEmpty()) allPts.map { it.y }.average().toFloat() else state.canvasHeight * 0.55f

        val speed = when (recognized) {
            RecognizedShape.CAR -> 235f
            RecognizedShape.PLANE, RecognizedShape.ROCKET -> 290f
            RecognizedShape.BIRD, RecognizedShape.BUTTERFLY -> 210f
            RecognizedShape.CAT, RecognizedShape.DOG, RecognizedShape.DINOSAUR -> 165f
            else -> 125f
        }

        val shapeLabel = recognition.customNameArabic?.takeIf { it.isNotBlank() }
            ?: appContext.getString(recognized.labelRes)

        val living = LivingObject(
            id = friendIdCounter++,
            shape = recognized,
            x = centerX.coerceIn(state.canvasWidth * 0.25f, state.canvasWidth * 0.75f),
            y = centerY.coerceIn(state.canvasHeight * 0.28f, state.canvasHeight * 0.72f),
            vx = speed,
            vy = 0f,
            renderStyle = state.preferredRenderStyle,
            jumpHeight = 8f,
            jumpVelocity = 520f,
            nextJumpTimer = 1.6f,
            greetingTimer = if (recognition.isFromAi) 5.5f else 4.2f,
            displayNameArabic = shapeLabel,
            aiGreeting = recognition.greetingArabic,
            aiFunFact = recognition.funFactArabic,
            isAiRecognized = recognition.isFromAi,
            recognitionConfidence = recognition.confidence,
            accentColor = state.selectedColor,
            sourceStrokes = strokes,
            transformProgress = 0.05f,
            spawnPulse = 1f,
        )

        val earnedStars = when {
            accuracy != null && accuracy >= 85 -> 40
            accuracy != null && accuracy >= 70 -> 25
            accuracy != null -> 15
            recognition.isFromAi -> recognition.bonusStars.coerceIn(12, 30)
            else -> 10
        }
        viewModelScope.launch {
            settingsStore.addStars(earnedStars)
        }

        val burst = AnimationEngine.spawnTransformBurst(centerX, centerY, state.selectedColor)
        if (accuracy != null && accuracy >= 80) {
            soundManager.playCelebrationFanfare()
            viewModelScope.launch {
                settingsStore.saveBestChallengeScore(recognized.name, accuracy)
            }
        } else {
            soundManager.playMagicTransform()
            if (accuracy != null) {
                viewModelScope.launch {
                    settingsStore.saveBestChallengeScore(recognized.name, accuracy)
                }
            }
        }

        viewModelScope.launch {
            delay(360L)
            if (settings.value.voiceEnabled) {
                val aiGreet = recognition.greetingArabic
                if (recognition.isFromAi && !aiGreet.isNullOrBlank()) {
                    speechManager.speakText(aiGreet)
                } else {
                    speechManager.speakShapeName(shapeLabel, includeGreeting = true)
                }
            }
        }

        if (recognized == RecognizedShape.CAR) {
            viewModelScope.launch {
                delay(160L)
                soundManager.playEngineRev()
            }
        } else {
            viewModelScope.launch {
                delay(180L)
                soundManager.playSoundForShape(recognized)
            }
        }

        val confidencePercent = (recognition.confidence * 100f).toInt().coerceIn(50, 99)
        val toastText = if (aiErrorNote != null) {
            "${appContext.getString(R.string.ai_local_fallback_prefix)}: $shapeLabel ($confidencePercent%)\n$aiErrorNote"
        } else {
            appContext.getString(R.string.msg_transformed_confidence, shapeLabel, confidencePercent)
        }
        _uiState.update {
            it.copy(
                livingObject = living,
                particles = it.particles + burst,
                lastChallengeScore = accuracy,
                kidsCountdownSec = null,
                toastMessage = toastText,
            )
        }
    }

    fun toggleRenderStyle() {
        soundManager.playClickPop()
        _uiState.update { state ->
            val next = if (state.preferredRenderStyle == ObjectRenderStyle.EXTRUDED_3D) {
                ObjectRenderStyle.CARTOON
            } else {
                ObjectRenderStyle.EXTRUDED_3D
            }
            state.copy(
                preferredRenderStyle = next,
                livingObject = state.livingObject?.copy(renderStyle = next, spawnPulse = 0.6f),
            )
        }
    }

    fun speakCurrentShape() {
        val obj = _uiState.value.livingObject ?: return
        val greet = obj.aiGreeting
        if (obj.isAiRecognized && !greet.isNullOrBlank()) {
            speechManager.speakText(greet)
        } else {
            val label = obj.displayNameArabic ?: appContext.getString(obj.shape.labelRes)
            speechManager.speakShapeName(label, includeGreeting = true)
        }
        soundManager.vibrateLight()
        _uiState.update {
            it.copy(livingObject = obj.copy(greetingTimer = 4.2f, jumpVelocity = 440f))
        }
    }

    fun onLivingObjectTap(tapOffset: Offset) {
        val obj = _uiState.value.livingObject ?: return
        val dist = hypot(tapOffset.x - obj.x, tapOffset.y - (obj.y - obj.jumpHeight))
        if (dist <= 165f * obj.scale) {
            soundManager.playSoundForShape(obj.shape)
            val burst = AnimationEngine.spawnTransformBurst(obj.x, obj.y - obj.jumpHeight, obj.accentColor).take(16)
            _uiState.update {
                it.copy(
                    livingObject = obj.copy(
                        suspensionOffset = -14f,
                        jumpVelocity = 500f,
                        spinTimer = 0.85f,
                        boostTimer = 1.0f,
                    ),
                    particles = (it.particles + burst).takeLast(160),
                )
            }
        } else {
            // لمس أي مكان في ساحة اللعب ينشر شرارات مرحة ويدعو الكائن للركض نحوه!
            soundManager.playClickPop()
            val burst = AnimationEngine.spawnTransformBurst(tapOffset.x, tapOffset.y, Color(0xFF00F5D4)).take(12)
            _uiState.update {
                it.copy(
                    livingObject = obj.copy(attractTargetX = tapOffset.x, jumpVelocity = obj.jumpVelocity.coerceAtLeast(320f)),
                    particles = (it.particles + burst).takeLast(160),
                )
            }
        }
    }

    fun onLivingObjectDrag(newPosition: Offset) {
        val obj = _uiState.value.livingObject ?: return
        val dx = newPosition.x - obj.x
        _uiState.update {
            it.copy(
                livingObject = obj.copy(
                    x = newPosition.x.coerceIn(70f, it.canvasWidth - 70f),
                    y = newPosition.y.coerceIn(140f, it.canvasHeight - 160f),
                    facingRight = if (kotlin.math.abs(dx) > 4f) dx > 0f else obj.facingRight,
                ),
            )
        }
    }

    fun onLivingObjectScale(scaleFactor: Float) {
        val obj = _uiState.value.livingObject ?: return
        _uiState.update {
            it.copy(
                livingObject = obj.copy(
                    scale = (obj.scale * scaleFactor).coerceIn(0.55f, 2.2f),
                ),
            )
        }
    }

    fun honkObject() {
        val obj = _uiState.value.livingObject ?: return
        soundManager.playSoundForShape(obj.shape)
        val sparks = AnimationEngine.spawnDustBurst(obj.x, obj.y + 38f, 8)
        _uiState.update {
            it.copy(
                livingObject = obj.copy(suspensionOffset = -14f),
                particles = it.particles + sparks,
            )
        }
    }

    fun boostObject() {
        soundManager.playEngineRev()
        soundManager.vibrateLight()
        val obj = _uiState.value.livingObject ?: return
        val sparks = AnimationEngine.spawnTransformBurst(obj.x, obj.y, Color(0xFFFFD60A)).take(18)
        _uiState.update {
            it.copy(
                livingObject = obj.copy(boostTimer = 2.0f),
                particles = it.particles + sparks,
            )
        }
    }

    fun stepAnimationFrame(dtSeconds: Float) {
        val state = _uiState.value
        val hasAtmosphere = state.atmosphere != ArAtmosphere.NONE
        if (state.livingObject == null && state.companions.isEmpty() && state.particles.isEmpty() && !hasAtmosphere) return

        var updatedParticles = AnimationEngine.stepParticles(state.particles, dtSeconds)
        if (hasAtmosphere && (state.livingObject != null || state.companions.isNotEmpty())) {
            atmosphereSpawnAccum += dtSeconds
            if (atmosphereSpawnAccum >= 0.14f) {
                atmosphereSpawnAccum = 0f
                AnimationEngine.spawnAtmosphereParticle(
                    atmosphere = state.atmosphere,
                    canvasWidth = state.canvasWidth,
                    canvasHeight = state.canvasHeight,
                )?.let { p ->
                    updatedParticles = (updatedParticles + p).takeLast(175)
                }
            }
        }

        val env = state.environmentState
        val harmony = settings.value.environmentBlendingEnabled
        val horizon = surfaceState.value.horizonRatio

        var updatedObj = state.livingObject
        if (updatedObj != null) {
            val result = AnimationEngine.stepLivingObject(
                obj = updatedObj,
                dt = dtSeconds,
                canvasWidth = state.canvasWidth,
                canvasHeight = state.canvasHeight,
                surfaceHorizonRatio = horizon,
                environment = env,
                harmonyEnabled = harmony,
            )
            updatedObj = result.obj
            if (result.spawnedParticles.isNotEmpty()) {
                updatedParticles = (updatedParticles + result.spawnedParticles).takeLast(175)
            }
            if (result.collidedEdge) {
                soundManager.playCollisionBounce()
            }
            if (result.avoidedObstacle) {
                val now = System.currentTimeMillis()
                if (now - lastObstacleToastMs > 3800L) {
                    lastObstacleToastMs = now
                    soundManager.vibrateLight()
                    _uiState.update {
                        it.copy(toastMessage = appContext.getString(R.string.env_obstacle_avoided))
                    }
                }
            }
        }

        // تحريك جميع الأصدقاء المرافقين + تفاعلهم عند التلاقي مع الشكل الرئيسي!
        var updatedCompanions = state.companions.map { companion ->
            val res = AnimationEngine.stepLivingObject(
                obj = companion,
                dt = dtSeconds,
                canvasWidth = state.canvasWidth,
                canvasHeight = state.canvasHeight,
                surfaceHorizonRatio = horizon,
                environment = env,
                harmonyEnabled = harmony,
            )
            if (res.spawnedParticles.isNotEmpty()) {
                updatedParticles = (updatedParticles + res.spawnedParticles).takeLast(175)
            }
            res.obj
        }

        if (updatedObj != null && updatedCompanions.isNotEmpty()) {
            val now = System.currentTimeMillis()
            if (now - lastFriendBumpMs > 2200L) {
                val main = updatedObj
                val bumpedIdx = updatedCompanions.indexOfFirst { c ->
                    hypot(c.x - main.x, c.y - main.y) < 105f
                }
                if (bumpedIdx >= 0) {
                    lastFriendBumpMs = now
                    val friend = updatedCompanions[bumpedIdx]
                    updatedObj = main.copy(jumpVelocity = 420f, vx = -main.vx)
                    updatedCompanions = updatedCompanions.toMutableList().apply {
                        this[bumpedIdx] = friend.copy(jumpVelocity = 420f, vx = -friend.vx)
                    }
                    updatedParticles = (updatedParticles + AnimationEngine.spawnTransformBurst(
                        (main.x + friend.x) * 0.5f,
                        (main.y + friend.y) * 0.5f,
                        Color(0xFFFF2E93),
                    ).take(12)).takeLast(175)
                    soundManager.playClickPop()
                }
            }
        }

        _uiState.update {
            it.copy(
                livingObject = updatedObj,
                companions = updatedCompanions,
                particles = updatedParticles,
            )
        }
    }

    fun toggleRecording() {
        val state = _uiState.value
        if (state.isRecording) {
            recordingJob?.cancel()
            _uiState.update { it.copy(isRecording = false, recordingSeconds = 0) }
            saveCurrentArtwork(fromRecording = true)
        } else {
            soundManager.playClickPop()
            _uiState.update {
                it.copy(
                    isRecording = true,
                    recordingSeconds = 0,
                    toastMessage = appContext.getString(R.string.msg_recording_started),
                )
            }
            recordingJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _uiState.update { it.copy(recordingSeconds = it.recordingSeconds + 1) }
                }
            }
        }
    }

    fun saveCurrentArtwork(fromRecording: Boolean = false, openShareAfter: Boolean = false) {
        val state = _uiState.value
        if (!state.hasDrawing && state.livingObject == null) {
            showToast(appContext.getString(R.string.msg_draw_first))
            return
        }
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val shape = state.livingObject?.shape ?: ShapeRecognizer.recognize(state.strokes)
            val shapeLabel = appContext.getString(shape.labelRes)
            val modeLabel = appContext.getString(state.mode.labelRes)

            val savedFile = MediaExportManager.renderAndSaveArtwork(
                context = appContext,
                strokes = state.strokes,
                livingObject = state.livingObject,
                sourceWidth = state.canvasWidth,
                sourceHeight = state.canvasHeight,
                shapeTitleArabic = shapeLabel,
            )

            repository.saveDrawing(
                DrawingEntity(
                    title = shapeLabel,
                    shapeType = shape.name,
                    imagePath = savedFile.absolutePath,
                    modeName = modeLabel,
                    accuracyScore = state.lastChallengeScore ?: 0,
                ),
            )

            soundManager.playMagicTransform()
            _uiState.update {
                it.copy(
                    isSaving = false,
                    lastSavedFile = savedFile,
                    showShareSheet = openShareAfter,
                    toastMessage = appContext.getString(
                        if (fromRecording) R.string.msg_recording_saved else R.string.msg_saved_gallery,
                    ),
                )
            }
        }
    }

    fun shareFile(file: File, targetPackage: String? = null) {
        val msg = appContext.getString(R.string.msg_share_text)
        val launchedExact = MediaExportManager.shareImage(appContext, file, msg, targetPackage)
        if (!launchedExact && !targetPackage.isNullOrBlank()) {
            showToast(appContext.getString(R.string.msg_app_not_installed))
        }
        _uiState.update { it.copy(showShareSheet = false) }
    }

    fun deleteGalleryItem(id: Int, imagePath: String) {
        viewModelScope.launch {
            runCatching { File(imagePath).delete() }
            repository.deleteDrawing(id)
            showToast(appContext.getString(R.string.msg_deleted))
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun shareAppApk(activityContext: Context) {
        if (_uiState.value.isSharingApk) return
        soundManager.playClickPop()
        _uiState.update { it.copy(isSharingApk = true) }
        val chooserTitle = appContext.getString(R.string.msg_apk_share_chooser)
        val shareMessage = appContext.getString(R.string.msg_apk_share_text)

        viewModelScope.launch {
            val result = MediaExportManager.shareAppApk(
                context = activityContext,
                chooserTitle = chooserTitle,
                shareMessage = shareMessage,
            )
            _uiState.update { it.copy(isSharingApk = false) }
            when (result) {
                is MediaExportManager.ApkShareResult.Success -> {
                    if (result.isSplitBaseOnly) {
                        Toast.makeText(
                            activityContext,
                            appContext.getString(R.string.msg_apk_split_note),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                is MediaExportManager.ApkShareResult.Error -> {
                    Toast.makeText(
                        activityContext,
                        appContext.getString(R.string.msg_apk_share_error),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    fun clearAppCache(context: Context) {
        viewModelScope.launch {
            MediaExportManager.clearCache(context)
            Toast.makeText(
                context,
                appContext.getString(R.string.msg_cache_cleared),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    // Settings updates
    fun setSoundEnabled(value: Boolean) = viewModelScope.launch { settingsStore.setSoundEnabled(value) }
    fun setVoiceEnabled(value: Boolean) = viewModelScope.launch { settingsStore.setVoiceEnabled(value) }
    fun setEnvironmentBlendingEnabled(value: Boolean) = viewModelScope.launch { settingsStore.setEnvironmentBlendingEnabled(value) }
    fun setVibrationEnabled(value: Boolean) = viewModelScope.launch { settingsStore.setVibrationEnabled(value) }
    fun setShowArGrid(value: Boolean) = viewModelScope.launch { settingsStore.setShowArGrid(value) }
    fun setHandTrackingEnabled(value: Boolean) = viewModelScope.launch { settingsStore.setHandTrackingEnabled(value) }
    fun setHandTrackingSensitivity(value: Float) = viewModelScope.launch { settingsStore.setHandTrackingSensitivity(value) }
    fun setGlowIntensity(value: Float) = viewModelScope.launch { settingsStore.setGlowIntensity(value) }
    fun setCameraDimLevel(value: Float) = viewModelScope.launch { settingsStore.setCameraDimLevel(value) }
    fun setOnboardingCompleted(value: Boolean) = viewModelScope.launch { settingsStore.setOnboardingCompleted(value) }

    override fun onCleared() {
        super.onCleared()
        surfaceDetector.stop()
        speechManager.shutdown()
        recordingJob?.cancel()
        kidsAutoTransformJob?.cancel()
    }
}
