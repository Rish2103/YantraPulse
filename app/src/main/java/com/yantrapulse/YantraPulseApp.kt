package com.yantrapulse

import android.app.Application
import com.yantrapulse.data.YantraDatabase
import com.yantrapulse.data.YantraRepository
import com.yantrapulse.export.BilingualTtsSpeaker
import com.yantrapulse.ml.AnomalyClassifier
import com.yantrapulse.reasoning.HybridReasoningEngine
import com.yantrapulse.sensors.ScanSessionCoordinator

class AppContainer(app: Application) {
    val database = YantraDatabase.getInstance(app)
    val repository = YantraRepository(database.yantraDao())
    val classifier = AnomalyClassifier(app)
    val sessionCoordinator = ScanSessionCoordinator(app, repository, classifier)
    val reasoningEngine = HybridReasoningEngine(app)
    val ttsSpeaker = BilingualTtsSpeaker(app)
}

class YantraPulseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.classifier.close()
        container.ttsSpeaker.shutdown()
        super.onTerminate()
    }
}
