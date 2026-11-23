/*
 * Copyright (C) 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package moe.matsuri.nb4a.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.core.graphics.ColorUtils
import androidx.preference.DropDownPreference
import androidx.preference.PreferenceViewHolder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.theme.LiquidGlass

/**
 * Bend [DropDownPreference] to support
 * [Simple Menus](https://material.google.com/components/menus.html#menus-behavior).
 */


open class SimpleMenuPreference
@JvmOverloads constructor(
    context: Context?,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.preference.R.attr.dropdownPreferenceStyle,
    defStyleRes: Int = 0
) : DropDownPreference(context!!, attrs, defStyleAttr, defStyleRes) {

    private lateinit var mAdapter: SimpleMenuAdapter

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val mSpinner = holder.itemView.findViewById<Spinner>(R.id.spinner)
        mSpinner.layoutParams.width = ViewGroup.LayoutParams.WRAP_CONTENT
        if (!LiquidGlass.isClassic()) {
            mSpinner.setPopupBackgroundDrawable(
                LiquidGlass.createGlassDrawable(context, cornerRadiusDp = 22f, strong = true)
            )
        }
    }

    override fun createAdapter(): ArrayAdapter<CharSequence?> {
        val layout = if (LiquidGlass.isClassic()) android.R.layout.simple_spinner_dropdown_item
            else R.layout.simple_menu_dropdown_item
        mAdapter = SimpleMenuAdapter(getContext(), layout)
        return mAdapter
    }

    override fun setValue(value: String?) {
        super.setValue(value)
        if (::mAdapter.isInitialized) {
            mAdapter.currentPosition = entryValues.indexOf(value)
            mAdapter.notifyDataSetChanged()
        }
    }

    private class SimpleMenuAdapter(context: Context, resource: Int) :
        ArrayAdapter<CharSequence?>(context, resource) {

        var currentPosition = -1

        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View = super.getDropDownView(position, convertView, parent)
            if (LiquidGlass.isClassic()) return view
            view.attachJellyTouch(squashX = 0.92f, squashY = 0.88f, cornerRadiusDp = 16f)
            if (position == currentPosition) {
                val accent = LiquidGlass.accentColor(context)
                view.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = LiquidGlass.dp(context, 16f)
                    setColor(ColorUtils.setAlphaComponent(accent, if (LiquidGlass.isDark(context)) 72 else 36))
                    setStroke(LiquidGlass.dpPx(context, 1f).coerceAtLeast(1), ColorUtils.setAlphaComponent(accent, 110))
                }
            } else {
                view.setBackgroundColor(Color.TRANSPARENT)
            }
            return view
        }
    }
}
