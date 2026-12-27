package com.genehub.app.data.api

import com.genehub.app.BuildConfig

object ApiConfig {
    val webBaseUrl: String = BuildConfig.WEB_BASE_URL.trimEnd('/')
    val genomicsBaseUrl: String = BuildConfig.GENOMICS_BASE_URL.trimEnd('/')
    val epidemiologyBaseUrl: String = BuildConfig.EPIDEMIOLOGY_BASE_URL.trimEnd('/')
    const val SESSION_COOKIE_NAME = "geno_session"
}
