package com.kebabcart.pos

import android.app.Application
import com.kebabcart.pos.data.PosDatabase

class PosApp : Application() {
    val db: PosDatabase by lazy { PosDatabase.open(this) }
}
