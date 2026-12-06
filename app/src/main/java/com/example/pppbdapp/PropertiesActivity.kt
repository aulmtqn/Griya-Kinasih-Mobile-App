package com.example.pppbdapp

import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.PropertyItem
import com.google.android.material.card.MaterialCardView

class PropertiesActivity : AppCompatActivity() {

    private var selectedType: String? = null
    private var selectedSort: String? = null

    private lateinit var etSearch: EditText
    private lateinit var chipSemua: TextView
    private lateinit var chipKos: TextView
    private lateinit var chipRuko: TextView
    private lateinit var chipSortDefault: TextView
    private lateinit var chipSortAsc: TextView
    private lateinit var chipSortDesc: TextView

    private lateinit var tvResultCount: TextView
    private lateinit var layoutLoading: View
    private lateinit var layoutError: View
    private lateinit var tvErrorMsg: TextView
    private lateinit var layoutEmpty: View
    private lateinit var containerCatalog: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_properties)

        val headerInner = findViewById<View>(R.id.headerPropertiesInner)
        val bottomNav = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.propertiesRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerInner.setPadding(
                UiKit.dp(this, 18),
                bars.top + UiKit.dp(this, 14),
                UiKit.dp(this, 18),
                UiKit.dp(this, 12)
            )
            bottomNav.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        etSearch = findViewById(R.id.etSearchProperty)
        chipSemua = findViewById(R.id.chipFilterSemua)
        chipKos = findViewById(R.id.chipFilterKos)
        chipRuko = findViewById(R.id.chipFilterRuko)
        chipSortDefault = findViewById(R.id.chipSortDefault)
        chipSortAsc = findViewById(R.id.chipSortAsc)
        chipSortDesc = findViewById(R.id.chipSortDesc)

        tvResultCount = findViewById(R.id.tvPropertiesResultCount)
        layoutLoading = findViewById(R.id.layoutPropsLoading)
        layoutError = findViewById(R.id.layoutPropsError)
        tvErrorMsg = findViewById(R.id.tvPropsErrorMsg)
        layoutEmpty = findViewById(R.id.layoutPropsEmpty)
        containerCatalog = findViewById(R.id.containerPropertyCatalog)

        UiKit.setupBottomNav(this, UiKit.NavTab.PROPERTI)
        setupControls()
        loadCatalog()
    }

    private fun setupControls() {
        findViewById<View>(R.id.btnSearchSubmit).setOnClickListener {
            loadCatalog()
        }
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadCatalog()
                true
            } else {
                false
            }
        }

        chipSemua.setOnClickListener {
            selectedType = null
            updateChipStyles()
            loadCatalog()
        }
        chipKos.setOnClickListener {
            selectedType = "kos"
            updateChipStyles()
            loadCatalog()
        }
        chipRuko.setOnClickListener {
            selectedType = "ruko"
            updateChipStyles()
            loadCatalog()
        }

        chipSortDefault.setOnClickListener {
            selectedSort = null
            updateChipStyles()
            loadCatalog()
        }
        chipSortAsc.setOnClickListener {
            selectedSort = "asc"
            updateChipStyles()
            loadCatalog()
        }
        chipSortDesc.setOnClickListener {
            selectedSort = "desc"
            updateChipStyles()
            loadCatalog()
        }

        findViewById<View>(R.id.btnPropsRetry).setOnClickListener { loadCatalog() }
        findViewById<View>(R.id.btnPropsResetFilter).setOnClickListener {
            etSearch.setText("")
            selectedType = null
            selectedSort = null
            updateChipStyles()
            loadCatalog()
        }
    }

    private fun updateChipStyles() {
        fun styleCat(tv: TextView, active: Boolean, activeBg: Int) {
            tv.setBackgroundResource(if (active) activeBg else R.drawable.bg_filter_chip_inactive)
            tv.setTextColor(
                ContextCompat.getColor(this, if (active) R.color.white else R.color.button_text)
            )
        }
        styleCat(chipSemua, selectedType == null, R.drawable.bg_filter_chip_semua_active)
        styleCat(chipKos, selectedType == "kos", R.drawable.bg_filter_chip_kos_active)
        styleCat(chipRuko, selectedType == "ruko", R.drawable.bg_filter_chip_ruko_active)

        fun styleSort(tv: TextView, active: Boolean) {
            tv.setBackgroundResource(
                if (active) R.drawable.bg_btn_lihat_detail_kos else R.drawable.bg_filter_chip_inactive
            )
            tv.setTextColor(
                ContextCompat.getColor(this, if (active) R.color.brand_800 else R.color.button_text)
            )
        }
        styleSort(chipSortDefault, selectedSort == null)
        styleSort(chipSortAsc, selectedSort == "asc")
        styleSort(chipSortDesc, selectedSort == "desc")
    }

    private fun loadCatalog() {
        val searchQuery = etSearch.text.toString().trim().takeIf { it.isNotEmpty() }
        layoutLoading.visibility = View.VISIBLE
        layoutError.visibility = View.GONE
        layoutEmpty.visibility = View.GONE
        containerCatalog.removeAllViews()

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx ->
                GriyaApi.getPropertiesSync(
                    context = ctx,
                    search = searchQuery,
                    type = selectedType,
                    sortPrice = selectedSort
                )
            },
            onComplete = { res ->
                layoutLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val list = res.data
                        tvResultCount.text = "Menampilkan ${list.size} properti"
                        if (list.isEmpty()) {
                            layoutEmpty.visibility = View.VISIBLE
                        } else {
                            renderCatalogList(list)
                        }
                    }
                    is ApiResult.Error -> {
                        tvResultCount.text = "Katalog tidak dapat dimuat"
                        tvErrorMsg.text = res.message
                        layoutError.visibility = View.VISIBLE
                    }
                }
            }
        )
    }

    private fun renderCatalogList(items: List<PropertyItem>) {
        containerCatalog.removeAllViews()
        for ((idx, prop) in items.withIndex()) {
            val accentColor = ContextCompat.getColor(
                this,
                if (prop.isRuko) R.color.danger_700 else R.color.brand_800
            )
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = UiKit.dp(this@PropertiesActivity, 14)
                }
                radius = UiKit.dp(this@PropertiesActivity, 16).toFloat()
                cardElevation = UiKit.dp(this@PropertiesActivity, 2).toFloat()
                setCardBackgroundColor(ContextCompat.getColor(this@PropertiesActivity, R.color.white))
                strokeWidth = UiKit.dp(this@PropertiesActivity, 1)
                strokeColor = ContextCompat.getColor(this@PropertiesActivity, R.color.card_stroke)
                isClickable = true
                isFocusable = true
            }

            val wrapper = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }

            val mediaFrame = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiKit.dp(this@PropertiesActivity, 165)
                )
                setBackgroundResource(
                    if (prop.isRuko) R.drawable.bg_ruko_media_gradient else R.drawable.bg_kos_media_gradient
                )
            }

            val iv = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            ImageLoader.load(iv, prop.primaryImageUrl)
            mediaFrame.addView(iv)

            mediaFrame.addView(TextView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@PropertiesActivity, 24)
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    marginStart = UiKit.dp(this@PropertiesActivity, 12)
                    topMargin = UiKit.dp(this@PropertiesActivity, 12)
                }
                setBackgroundResource(R.drawable.bg_pill_category_white)
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@PropertiesActivity, 10), 0, UiKit.dp(this@PropertiesActivity, 10), 0)
                text = prop.categoryLabel
                textSize = 11f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
            })

            mediaFrame.addView(TextView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@PropertiesActivity, 24)
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    marginEnd = UiKit.dp(this@PropertiesActivity, 12)
                    topMargin = UiKit.dp(this@PropertiesActivity, 12)
                }
                setBackgroundResource(
                    if (prop.isAvailable) R.drawable.bg_status_available_pill else R.drawable.bg_status_unavailable_pill
                )
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@PropertiesActivity, 10), 0, UiKit.dp(this@PropertiesActivity, 10), 0)
                text = when {
                    prop.isAvailable -> "Tersedia (${prop.availableUnits} unit)"
                    prop.isMaintenance -> "Perlu Pemeriksaan"
                    else -> "Penuh (Waiting List)"
                }
                textSize = 10.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        this@PropertiesActivity,
                        if (prop.isAvailable) R.color.brand_800 else R.color.danger_800
                    )
                )
            })
            wrapper.addView(mediaFrame)

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@PropertiesActivity, 14)
                setPadding(p, p, p, p)
            }

            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = prop.name
                textSize = 17f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@PropertiesActivity, R.color.heading_text))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            if (prop.reviewsCount > 0) {
                titleRow.addView(TextView(this).apply {
                    text = "★ %.1f (%d)".format(prop.averageRating, prop.reviewsCount)
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@PropertiesActivity, R.color.warning_text))
                })
            }
            content.addView(titleRow)

            content.addView(TextView(this).apply {
                text = prop.address
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@PropertiesActivity, R.color.body_text))
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, UiKit.dp(this@PropertiesActivity, 4), 0, 0)
            })

            if (prop.facilities.isNotEmpty()) {
                val facSummary = prop.facilities.take(4).joinToString(" • ") { it.name }
                content.addView(TextView(this).apply {
                    text = facSummary
                    textSize = 11.5f
                    setTextColor(ContextCompat.getColor(this@PropertiesActivity, R.color.brand_700))
                    setPadding(0, UiKit.dp(this@PropertiesActivity, 6), 0, 0)
                })
            }

            val bottomRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, UiKit.dp(this@PropertiesActivity, 12), 0, 0)
            }

            bottomRow.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = "${FormatUtils.rupiah(prop.price)} ${prop.periodSuffix}"
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
            })

            val btnDetail = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(this@PropertiesActivity, 44)
                )
                setBackgroundResource(
                    if (prop.isRuko) R.drawable.bg_btn_lihat_detail_ruko else R.drawable.bg_btn_lihat_detail_kos
                )
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(this@PropertiesActivity, 16), 0, UiKit.dp(this@PropertiesActivity, 16), 0)
                text = "Lihat Detail"
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
            }
            bottomRow.addView(btnDetail)

            content.addView(bottomRow)
            wrapper.addView(content)
            card.addView(wrapper)

            val openDetail = View.OnClickListener {
                startActivity(PropertyDetailActivity.createIntent(this, prop.id))
            }
            card.setOnClickListener(openDetail)
            btnDetail.setOnClickListener(openDetail)
            containerCatalog.addView(card)
        }
    }
}
