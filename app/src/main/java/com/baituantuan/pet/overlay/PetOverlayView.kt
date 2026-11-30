package com.baituantuan.pet.overlay

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.ImageView
import android.widget.FrameLayout
import com.baituantuan.pet.R

class PetOverlayView(context: Context) : FrameLayout(context) {
    private val petImage = ImageView(context).apply {
        setImageResource(R.drawable.pet_standing_default)
        adjustViewBounds = true
        contentDescription = "白团团"
    }
    init {
        setBackgroundColor(Color.TRANSPARENT)
        addView(petImage, LayoutParams(220, 220, Gravity.CENTER))
    }
}
