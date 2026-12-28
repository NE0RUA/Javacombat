package cn.javacombat.adventure

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * High-readability mobile micro-lesson UI mirroring PC's MicroBriefing.vue:
 * - Hairline gradient progress bar (amber -> sky -> emerald)
 * - Hero plain-language explanation card
 * - 4-color semantic pill legend
 * - Numbered individual key-point cards with left semantic accent strips
 * - IDE-style horizontally scrollable Java code card with gutter line numbers,
 *   JavaSyntax highlighting, and one-tap clipboard copy
 * - Structured exam trap alert card & 2-dot pagination footer
 */
internal object LessonUi {

    private fun dp(activity: Activity, v: Int): Int =
        (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun roundBox(activity: Activity, fill: Int, rDp: Int, stroke: Int = 0, strokeDp: Int = 1) =
        GradientDrawable().apply {
            cornerRadius = dp(activity, rDp).toFloat()
            setColor(fill)
            if (stroke != 0) setStroke(dp(activity, strokeDp), stroke)
        }

    private fun withAlpha(color: Int, alpha: Int): Int =
        ((alpha.coerceIn(0, 255)) shl 24) or (color and 0x00FFFFFF)

    private fun dominantAccent(bullet: String, p: Palette): Int = when {
        bullet.contains("==") -> p.rose
        bullet.contains("++") -> p.emerald
        bullet.contains("**") -> p.amber
        else -> p.sky
    }

    fun progressBar(activity: Activity, progressFrac: Float, p: Palette): View {
        val track = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBox(activity, p.tint, 99)
        }
        val fill = View(activity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(p.amber, p.sky, p.emerald),
            ).apply { cornerRadius = dp(activity, 99).toFloat() }
        }
        val clamped = progressFrac.coerceIn(0.04f, 1f)
        track.addView(fill, LinearLayout.LayoutParams(0, dp(activity, 4), clamped))
        if (clamped < 1f) {
            track.addView(View(activity), LinearLayout.LayoutParams(0, dp(activity, 4), 1f - clamped))
        }
        return track
    }

    fun plainExplainCard(activity: Activity, plain: String, dark: Boolean, p: Palette): View {
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(activity, 14), dp(activity, 13), dp(activity, 14), dp(activity, 13))
            background = roundBox(activity, p.skyBg, 18, withAlpha(p.sky, 0x55))
        }
        val badge = TextView(activity).apply {
            text = "💡"
            textSize = 15f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(p.sky, 0x2E))
            }
        }
        wrap.addView(badge, LinearLayout.LayoutParams(dp(activity, 32), dp(activity, 32)).apply {
            marginEnd = dp(activity, 11)
        })
        val textCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(TextView(activity).apply {
            text = "大白话秒懂"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.sky)
        })
        textCol.addView(TextView(activity).apply {
            text = RichText.render(plain, dark, activity.resources.displayMetrics.density)
            textSize = 14f
            setTextColor(p.ink)
            setLineSpacing(0f, 1.36f)
            setPadding(0, dp(activity, 4), 0, 0)
        })
        wrap.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        return wrap
    }

    fun legendCard(activity: Activity, p: Palette): View {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        row.addView(TextView(activity).apply {
            text = "📖 本考点全覆盖精讲"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.ink)
        })
        val pills = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(activity, 8), 0, 0)
        }
        listOf(
            Triple("必考重点", p.amber, p.amberBg),
            Triple("语法/代码", p.sky, p.skyBg),
            Triple("正确结论", p.emerald, p.emeraldBg),
            Triple("易错警示", p.rose, p.roseBg),
        ).forEachIndexed { idx, (label, fg, bg) ->
            val chip = TextView(activity).apply {
                text = label
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(fg)
                setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 8), dp(activity, 4))
                background = roundBox(activity, bg, 99, withAlpha(fg, 0x44))
            }
            pills.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                if (idx > 0) marginStart = dp(activity, 6)
            })
        }
        row.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(pills)
        })
        return row
    }

    fun bulletCard(activity: Activity, index: Int, rawBullet: String, dark: Boolean, p: Palette): View {
        val accent = dominantAccent(rawBullet, p)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(activity, 0), dp(activity, 11), dp(activity, 13), dp(activity, 11))
            background = roundBox(activity, p.panel, 15, p.panelBorder)
        }
        // Subtle 3dp left semantic accent strip
        row.addView(View(activity).apply {
            background = roundBox(activity, accent, 99)
        }, LinearLayout.LayoutParams(dp(activity, 3), -1).apply {
            marginStart = dp(activity, 5)
            marginEnd = dp(activity, 9)
        })
        // Numbered circular step badge
        row.addView(TextView(activity).apply {
            text = index.toString()
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(accent, 0x24))
            }
        }, LinearLayout.LayoutParams(dp(activity, 22), dp(activity, 22)).apply {
            marginEnd = dp(activity, 9)
            topMargin = dp(activity, 1)
        })
        row.addView(TextView(activity).apply {
            text = RichText.render(rawBullet, dark, activity.resources.displayMetrics.density)
            textSize = 13.8f
            setTextColor(p.ink)
            setLineSpacing(0f, 1.38f)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    fun codeExampleCard(
        activity: Activity,
        code: String,
        p: Palette,
        motion: Boolean,
        onCopy: () -> Unit,
        onRun: () -> Unit,
    ): View {
        val cleanCode = code.trimEnd('\n', '\r')
        val lines = cleanCode.lines()
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBox(activity, 0xFF0B101D.toInt(), 18, withAlpha(p.emerald, 0x55))
        }

        // IDE Header bar
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 10), dp(activity, 9))
            background = GradientDrawable().apply {
                val r = dp(activity, 18).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(0xFF12192B.toInt())
            }
        }
        listOf(0xFFFF5F57.toInt(), 0xFFFEBC2E.toInt(), 0xFF28C840.toInt()).forEach { col ->
            header.addView(View(activity).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
            }, LinearLayout.LayoutParams(dp(activity, 8), dp(activity, 8)).apply { marginEnd = dp(activity, 5) })
        }
        header.addView(TextView(activity).apply {
            text = "</> 标准代码示例 · Java"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF6EE7B7.toInt())
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(activity, 6) })
        val copyBtn = TextView(activity).apply {
            text = "复制"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFBAE6FD.toInt())
            setPadding(dp(activity, 10), dp(activity, 4), dp(activity, 10), dp(activity, 4))
            background = roundBox(activity, 0x2438BDF8, 99, 0x4438BDF8)
            attachPressSpring { motion }
            setOnClickListener {
                val cm = activity.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("JavaCombat Code", cleanCode))
                SoundFx.play(Sfx.TICK)
                onCopy()
            }
        }
        header.addView(copyBtn)
        card.addView(header)

        // Horizontally scrollable gutter + highlighted Java code
        val codeScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
        }
        val codeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(activity, 10), dp(activity, 11), dp(activity, 14), dp(activity, 12))
        }
        val gutterText = lines.indices.joinToString("\n") { (it + 1).toString() }
        codeRow.addView(TextView(activity).apply {
            text = gutterText
            textSize = 12f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.END
            setTextColor(0xFF475569.toInt())
            setLineSpacing(0f, 1.34f)
            setPadding(0, 0, dp(activity, 8), 0)
        })
        codeRow.addView(View(activity).apply {
            setBackgroundColor(0x1EFFFFFF)
        }, LinearLayout.LayoutParams(dp(activity, 1), -1).apply {
            marginEnd = dp(activity, 10)
        })
        codeRow.addView(TextView(activity).apply {
            text = JavaSyntax.highlight(cleanCode, dark = true)
            textSize = 12.2f
            typeface = Typeface.MONOSPACE
            setTextColor(0xFFE2E8F0.toInt())
            setLineSpacing(0f, 1.34f)
            setTextIsSelectable(true)
        })
        codeScroll.addView(codeRow)
        card.addView(codeScroll)

        // Footer CTA button
        val footerDivider = View(activity).apply { setBackgroundColor(0x16FFFFFF) }
        card.addView(footerDivider, LinearLayout.LayoutParams(-1, dp(activity, 1)))
        val runBar = TextView(activity).apply {
            text = "▶ 在代码锻造坊试跑"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFF6EE7B7.toInt())
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            attachPressSpring { motion }
            setOnClickListener {
                SoundFx.play(Sfx.CLICK, 0.85f)
                onRun()
            }
        }
        card.addView(runBar)
        return card
    }

    fun trapCard(activity: Activity, rawTrap: String, dark: Boolean, p: Palette): View {
        val bodyText = rawTrap
            .removePrefix("考场陷阱：")
            .removePrefix("易错陷阱：")
            .trim()
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(activity, 13), dp(activity, 12), dp(activity, 13), dp(activity, 12))
            background = roundBox(activity, p.roseBg, 16, withAlpha(p.rose, 0x60))
        }
        wrap.addView(TextView(activity).apply {
            text = "⚠"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(p.rose)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(p.rose, 0x2A))
            }
        }, LinearLayout.LayoutParams(dp(activity, 28), dp(activity, 28)).apply {
            marginEnd = dp(activity, 10)
        })
        val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(activity).apply {
            text = "考场易错陷阱"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.rose)
        })
        col.addView(TextView(activity).apply {
            text = RichText.render(bodyText, dark, activity.resources.displayMetrics.density)
            textSize = 13.5f
            setTextColor(p.ink)
            setLineSpacing(0f, 1.35f)
            setPadding(0, dp(activity, 3), 0, 0)
        })
        wrap.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        return wrap
    }

    fun paginationFooter(
        activity: Activity,
        cardIdx: Int,
        totalCards: Int,
        subPage: Int,
        p: Palette,
        motion: Boolean,
        onPrev: () -> Unit,
        onJumpSub: (Int) -> Unit,
        onNext: () -> Unit,
    ): View {
        val totalPages = (totalCards * 2).coerceAtLeast(1)
        val flatPage = cardIdx * 2 + subPage
        val isFirst = flatPage <= 0
        val isLast = flatPage >= totalPages - 1
        val nextText = when {
            subPage == 0 -> "考点精讲 ›"
            cardIdx < totalCards - 1 -> "下一知识点 ›"
            else -> "完成本节 ✓"
        }

        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 4), dp(activity, 14), dp(activity, 4), dp(activity, 2))
        }

        val prevBtn = TextView(activity).apply {
            text = "‹ 上一页"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(activity, 42)
            setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8))
            setTextColor(if (isFirst) p.sub else p.blue)
            alpha = if (isFirst) 0.38f else 1f
            background = roundBox(activity, p.tint, 99)
            if (!isFirst) {
                attachPressSpring { motion }
                setOnClickListener { onPrev() }
            }
        }
        bar.addView(prevBtn)

        val center = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val dots = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf(0 to p.amber, 1 to p.sky).forEachIndexed { idx, (sp, col) ->
            val active = subPage == sp
            val dot = View(activity).apply {
                background = roundBox(activity, if (active) col else withAlpha(p.sub, 0x55), 99)
                setOnClickListener { onJumpSub(sp) }
            }
            dots.addView(dot, LinearLayout.LayoutParams(dp(activity, if (active) 20 else 8), dp(activity, 7)).apply {
                if (idx > 0) marginStart = dp(activity, 5)
            })
        }
        center.addView(dots)
        center.addView(TextView(activity).apply {
            text = "第 ${flatPage + 1} / $totalPages 页"
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTextColor(p.sub)
            setPadding(0, dp(activity, 4), 0, 0)
        })
        bar.addView(center, LinearLayout.LayoutParams(0, -2, 1f))

        val nextBtn = TextView(activity).apply {
            text = nextText
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(activity, 42)
            setPadding(dp(activity, 14), dp(activity, 8), dp(activity, 14), dp(activity, 8))
            setTextColor(Color.WHITE)
            background = roundBox(activity, if (isLast) p.emerald else p.accent, 99)
            attachPressSpring { motion }
            setOnClickListener { onNext() }
        }
        bar.addView(nextBtn)
        return bar
    }
}
