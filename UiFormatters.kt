package com.example.leaf.utils

import android.content.Context
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import androidx.core.content.ContextCompat
import com.example.leaf.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object UiFormatters {
    fun styledBrandTitle(context: Context): SpannableString {
        val text = "CropGuardAI"
        val spannable = SpannableString(text)
        val emerald = ContextCompat.getColor(context, R.color.emerald_primary)
        spannable.setSpan(
            ForegroundColorSpan(emerald),
            4,
            9,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return spannable
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }
}
