package com.kieronquinn.app.smartspacer.ui.views.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.TextAppearanceSpan
import android.text.style.TypefaceSpan
import android.util.AttributeSet
import android.widget.TextView
import com.kieronquinn.app.smartspacer.utils.extensions.convertToGoogleSans

@SuppressLint("AppCompatCustomView")
class WidgetTextView constructor(
    context: Context, attributeSet: AttributeSet?
): TextView(context, attributeSet) {

    override fun setTypeface(tf: Typeface?, style: Int) {
        super.setTypeface(tf?.convertToGoogleSans(), style)
    }

    override fun setTypeface(tf: Typeface?) {
        super.setTypeface(tf?.convertToGoogleSans())
    }

    override fun setText(text: CharSequence?, type: BufferType?) {
        val processedText = if (text is Spanned) {
            convertTypefaceSpans(text)
        } else {
            text
        }
        super.setText(processedText, type)
    }

    private fun convertTypefaceSpans(spanned: Spanned): Spannable {
        val spannable = SpannableStringBuilder(spanned)

        // 1. Convert TypefaceSpans
        val typefaceSpans = spannable.getSpans(0, spannable.length, TypefaceSpan::class.java)
        for (span in typefaceSpans) {
            val start = spannable.getSpanStart(span)
            val end = spannable.getSpanEnd(span)
            val flags = spannable.getSpanFlags(span)

            // Retrieve Typeface from span or resolve its family string
            val existingTypeface = span.typeface
                ?: span.family?.let { Typeface.create(it, Typeface.NORMAL) }
                ?: Typeface.DEFAULT

            val convertedTypeface = existingTypeface.convertToGoogleSans()

            spannable.removeSpan(span)
            spannable.setSpan(TypefaceSpan(convertedTypeface), start, end, flags)
        }

        // 2. Convert TextAppearanceSpans that specify a font family
        val appearanceSpans = spannable.getSpans(0, spannable.length, TextAppearanceSpan::class.java)
        for (span in appearanceSpans) {
            if (span.family != null) {
                val start = spannable.getSpanStart(span)
                val end = spannable.getSpanEnd(span)
                val flags = spannable.getSpanFlags(span)

                val existingTypeface = Typeface.create(span.family, span.textStyle)
                val convertedTypeface = existingTypeface.convertToGoogleSans()

                val newAppearanceSpan = TextAppearanceSpan(
                    null, // Clear family string so it uses our TypefaceSpan font
                    span.textStyle,
                    span.textSize,
                    span.textColor,
                    span.linkTextColor
                )
                spannable.removeSpan(span)
                spannable.setSpan(newAppearanceSpan, start, end, flags)
                spannable.setSpan(TypefaceSpan(convertedTypeface), start, end, flags)
            }
        }

        return spannable
    }

}