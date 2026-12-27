package com.genehub.app

import android.app.Application
import com.genehub.app.data.api.GeneHubApiClient
import com.genehub.app.data.repository.GeneHubRepository
import com.genehub.app.data.session.SessionStore

class GeneHubApplication : Application() {
    lateinit var sessionStore: SessionStore
        private set

    lateinit var apiClient: GeneHubApiClient
        private set

    lateinit var repository: GeneHubRepository
        private set

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(this)
        apiClient = GeneHubApiClient(tokenProvider = { sessionStore.sessionToken.value })
        repository = GeneHubRepository(apiClient, sessionStore)
    }
}
