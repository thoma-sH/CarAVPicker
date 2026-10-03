package com.caravpicker

import android.app.Application

class CarAVPickerApp : Application() {
    val container by lazy { AppContainer(this) }
}
