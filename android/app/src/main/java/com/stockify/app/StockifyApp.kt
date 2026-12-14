package com.stockify.app

import android.app.Application

class StockifyApp : Application() {
    val container by lazy { AppContainer(this) }
}
