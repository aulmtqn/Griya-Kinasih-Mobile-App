package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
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
import com.example.pppbdapp.network.GalleryItem
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.PropertyItem
import com.example.pppbdapp.network.PublicSettings
import com.google.android.material.card.MaterialCardView

class HomeActivity : AppCompatActivity() {

    private var cachedSettings = PublicSettings.fromDictionary(null)

    private lateinit var tvNotificationBadge: TextView
    private lateinit var cardHomeAccountBanner: MaterialCardView
    private lateinit var tvBannerTitle: TextView
    private lateinit var tvBannerSubtitle: TextView
    private lateinit var tvBannerAction: TextView

    private lateinit var layoutHomeLoading: View
    private lateinit var layoutHomeError: View
    private lateinit var tvHomeErrorMsg: TextView
    private lateinit var tvHomeEmpty: View
    private lateinit var containerFeaturedProperties: LinearLayout
    private lateinit var sectionHomeGallery: View
    private lateinit var containerHomeGalleries: LinearLayout
    private lateinit var tvHomeAddressSummary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        val headerHomeInner = findViewById<View>(R.id.headerHomeInner)
        val bottomNavigationContainer = findViewById<View>(R.id.bottomNavigationContainer)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.homeRoot)) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            headerHomeInner.setPadding(
                UiKit.dp(this, 18),
                systemBars.top + UiKit.dp(this, 10),
                UiKit.dp(this, 18),
                UiKit.dp(this, 10)
            )
            bottomNavigationContainer.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }

        tvNotificationBadge = findViewById(R.id.tvNotificationBadge)
        cardHomeAccountBanner = findViewById(R.id.cardHomeAccountBanner)
        tvBannerTitle = findViewById(R.id.tvBannerTitle)
        tvBannerSubtitle = findViewById(R.id.tvBannerSubtitle)
        tvBannerAction = findViewById(R.id.tvBannerAction)

        layoutHomeLoading = findViewById(R.id.layoutHomeLoading)
        layoutHomeError = findViewById(R.id.layoutHomeError)
        tvHomeErrorMsg = findViewById(R.id.tvHomeErrorMsg)
        tvHomeEmpty = findViewById(R.id.tvHomeEmpty)
        containerFeaturedProperties = findViewById(R.id.containerFeaturedProperties)
        sectionHomeGallery = findViewById(R.id.sectionHomeGallery)
        containerHomeGalleries = findViewById(R.id.containerHomeGalleries)
        tvHomeAddressSummary = findViewById(R.id.tvHomeAddressSummary)

        UiKit.setupBottomNav(this, UiKit.NavTab.HOME)
        setupClickListeners()
        loadHomeData()
    }

    override fun onResume() {
        super.onResume()
        refreshAccountBanner()
        refreshUnreadNotifications()
    }

    private fun setupClickListeners() {
        findViewById<View>(R.id.btnNotification).setOnClickListener {
            if (!GoogleAuthManager.isLoggedIn(this)) {
                UiKit.openLoginScreen(this, "Silakan masuk untuk melihat notifikasi Anda.")
            } else {
                startActivity(Intent(this, NotificationsActivity::class.java))
            }
        }

        val openCatalog = View.OnClickListener {
            startActivity(Intent(this, PropertiesActivity::class.java))
        }
        findViewById<View>(R.id.btnSeeAllProperties).setOnClickListener(openCatalog)
        findViewById<View>(R.id.btnHeroBrowseProperties).setOnClickListener(openCatalog)

        findViewById<View>(R.id.btnHeroContactLocation).setOnClickListener {
            startActivity(Intent(this, ContactActivity::class.java))
        }

        findViewById<View>(R.id.btnHomeRetry).setOnClickListener {
            loadHomeData()
        }

        findViewById<View>(R.id.btnHomeOpenMaps).setOnClickListener {
            UiKit.openExternalUrl(this, cachedSettings.mapsUrl)
        }

        findViewById<View>(R.id.btnHomeWhatsApp).setOnClickListener {
            UiKit.openWhatsAppChat(
                this,
                cachedSettings.contactPhone,
                "Halo Pengelola Griya Kinasih, saya ingin bertanya mengenai ketersediaan unit kos/ruko."
            )
        }
    }

    private fun refreshAccountBanner() {
        if (!GoogleAuthManager.isLoggedIn(this)) {
            cardHomeAccountBanner.visibility = View.VISIBLE
            cardHomeAccountBanner.setCardBackgroundColor(ContextCompat.getColor(this, R.color.brand_50))
            cardHomeAccountBanner.strokeColor = ContextCompat.getColor(this, R.color.bijo_200)
            tvBannerTitle.text = "Mode Jelajah Tamu"
            tvBannerSubtitle.text = "Masuk dengan akun Google untuk booking properti atau memantau tagihan."
            tvBannerAction.text = "Masuk"
            cardHomeAccountBanner.setOnClickListener {
                UiKit.openLoginScreen(this)
            }
        } else if (!GoogleAuthManager.isWhatsappVerified(this)) {
            cardHomeAccountBanner.visibility = View.VISIBLE
            cardHomeAccountBanner.setCardBackgroundColor(ContextCompat.getColor(this, R.color.warning_bg))
            cardHomeAccountBanner.strokeColor = ContextCompat.getColor(this, R.color.warning_stroke)
            tvBannerTitle.text = "Verifikasi WhatsApp Belum Selesai"
            tvBannerSubtitle.text = "Verifikasi nomor WhatsApp Anda agar dapat melakukan booking unit."
            tvBannerAction.text = "Verifikasi"
            cardHomeAccountBanner.setOnClickListener {
                startActivity(Intent(this, WhatsAppVerificationActivity::class.java))
            }
        } else {
            cardHomeAccountBanner.visibility = View.VISIBLE
            cardHomeAccountBanner.setCardBackgroundColor(ContextCompat.getColor(this, R.color.brand_50))
            cardHomeAccountBanner.strokeColor = ContextCompat.getColor(this, R.color.bijo_200)
            tvBannerTitle.text = "Halo, ${GoogleAuthManager.getUserName(this)}"
            tvBannerSubtitle.text = "Akun Google & WhatsApp terverifikasi. Siap melakukan penyewaan."
            tvBannerAction.text = "Profil"
            cardHomeAccountBanner.setOnClickListener {
                startActivity(Intent(this, ProfileActivity::class.java))
            }
        }
    }

    private fun refreshUnreadNotifications() {
        if (!GoogleAuthManager.isLoggedIn(this)) {
            tvNotificationBadge.visibility = View.GONE
            return
        }
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getNotificationsSync(ctx, unreadOnly = true) },
            onComplete = { res ->
                if (res is ApiResult.Success) {
                    val count = res.data.size
                    if (count > 0) {
                        tvNotificationBadge.text = if (count > 9) "9+" else count.toString()
                        tvNotificationBadge.visibility = View.VISIBLE
                    } else {
                        tvNotificationBadge.visibility = View.GONE
                    }
                }
            }
        )
    }

    private fun loadHomeData() {
        layoutHomeLoading.visibility = View.VISIBLE
        layoutHomeError.visibility = View.GONE
        tvHomeEmpty.visibility = View.GONE
        containerFeaturedProperties.removeAllViews()

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPropertiesSync(ctx, perPage = 6) },
            onComplete = { res ->
                layoutHomeLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        val items = res.data.take(4)
                        if (items.isEmpty()) {
                            tvHomeEmpty.visibility = View.VISIBLE
                        } else {
                            renderFeaturedGrid(items)
                        }
                    }
                    is ApiResult.Error -> {
                        tvHomeErrorMsg.text = res.message
                        layoutHomeError.visibility = View.VISIBLE
                    }
                }
            }
        )

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getGalleriesSync(ctx) },
            onComplete = { res ->
                if (res is ApiResult.Success) {
                    renderGalleries(res.data)
                } else {
                    renderGalleries(emptyList())
                }
            }
        )

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPublicSettingsSync(ctx) },
            onComplete = { res ->
                if (res is ApiResult.Success) {
                    cachedSettings = res.data
                    tvHomeAddressSummary.text =
                        "${cachedSettings.contactAddress} • WA ${cachedSettings.contactPhone}"
                }
            }
        )
    }

    private fun renderFeaturedGrid(items: List<PropertyItem>) {
        containerFeaturedProperties.removeAllViews()
        val pairs = items.chunked(2)
        for ((rowIdx, rowItems) in pairs.withIndex()) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 2f
                isBaselineAligned = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx > 0) topMargin = UiKit.dp(this@HomeActivity, 12)
                }
            }
            for ((colIdx, prop) in rowItems.withIndex()) {
                val card = buildFeaturedPropertyCard(prop, isLeft = colIdx == 0)
                rowLayout.addView(card)
            }
            if (rowItems.size == 1) {
                rowLayout.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply {
                        marginStart = UiKit.dp(this@HomeActivity, 6)
                    }
                })
            }
            containerFeaturedProperties.addView(rowLayout)
        }
    }

    private fun buildFeaturedPropertyCard(prop: PropertyItem, isLeft: Boolean): MaterialCardView {
        val ctx = this
        val accentColor = ContextCompat.getColor(
            ctx,
            if (prop.isRuko) R.color.danger_700 else R.color.brand_800
        )

        return MaterialCardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (isLeft) marginEnd = UiKit.dp(ctx, 6) else marginStart = UiKit.dp(ctx, 6)
            }
            radius = UiKit.dp(ctx, 14).toFloat()
            cardElevation = UiKit.dp(ctx, 2).toFloat()
            setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.white))
            strokeWidth = UiKit.dp(ctx, 1)
            strokeColor = ContextCompat.getColor(ctx, R.color.card_stroke)
            isClickable = true
            isFocusable = true

            val inner = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
            }

            val mediaFrame = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiKit.dp(ctx, 112)
                )
                setBackgroundResource(
                    if (prop.isRuko) R.drawable.bg_ruko_media_gradient else R.drawable.bg_kos_media_gradient
                )
            }

            val imgView = ImageView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            ImageLoader.load(imgView, prop.primaryImageUrl)
            mediaFrame.addView(imgView)

            val catBadge = TextView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(ctx, 20)
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    marginStart = UiKit.dp(ctx, 8)
                    topMargin = UiKit.dp(ctx, 8)
                }
                setBackgroundResource(R.drawable.bg_pill_category_white)
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8), 0)
                text = prop.categoryLabel
                textSize = 10f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
            }
            mediaFrame.addView(catBadge)

            val statusBadge = TextView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    UiKit.dp(ctx, 20)
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    marginEnd = UiKit.dp(ctx, 8)
                    topMargin = UiKit.dp(ctx, 8)
                }
                setBackgroundResource(
                    if (prop.isAvailable) R.drawable.bg_status_available_pill else R.drawable.bg_status_unavailable_pill
                )
                gravity = Gravity.CENTER
                setPadding(UiKit.dp(ctx, 7), 0, UiKit.dp(ctx, 7), 0)
                text = when {
                    prop.isAvailable -> "Tersedia (${prop.availableUnits})"
                    prop.isMaintenance -> "Pemeriksaan"
                    else -> "Penuh"
                }
                textSize = 9.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        if (prop.isAvailable) R.color.brand_800 else R.color.danger_800
                    )
                )
            }
            mediaFrame.addView(statusBadge)
            inner.addView(mediaFrame)

            val body = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(ctx, 10)
                setPadding(p, p, p, p)
            }

            body.addView(TextView(ctx).apply {
                text = prop.name
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(ctx, R.color.heading_text))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            body.addView(TextView(ctx).apply {
                text = prop.address
                textSize = 11f
                setTextColor(ContextCompat.getColor(ctx, R.color.body_text))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, UiKit.dp(ctx, 2), 0, 0)
            })

            if (prop.reviewsCount > 0) {
                body.addView(TextView(ctx).apply {
                    text = "★ %.1f (%d ulasan)".format(prop.averageRating, prop.reviewsCount)
                    textSize = 10.5f
                    setTextColor(ContextCompat.getColor(ctx, R.color.warning_text))
                    setPadding(0, UiKit.dp(ctx, 3), 0, 0)
                })
            }

            body.addView(TextView(ctx).apply {
                text = "${FormatUtils.rupiah(prop.price)} ${prop.periodSuffix}"
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
                setPadding(0, UiKit.dp(ctx, 6), 0, UiKit.dp(ctx, 8))
            })

            val detailBtn = TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiKit.dp(ctx, 40)
                )
                setBackgroundResource(
                    if (prop.isRuko) R.drawable.bg_btn_lihat_detail_ruko else R.drawable.bg_btn_lihat_detail_kos
                )
                gravity = Gravity.CENTER
                text = "Lihat Detail"
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(accentColor)
            }
            body.addView(detailBtn)
            inner.addView(body)
            addView(inner)

            val openAction = View.OnClickListener {
                startActivity(PropertyDetailActivity.createIntent(ctx, prop.id))
            }
            setOnClickListener(openAction)
            detailBtn.setOnClickListener(openAction)
        }
    }

    private fun renderGalleries(items: List<GalleryItem>) {
        containerHomeGalleries.removeAllViews()
        val displayList = if (items.isNotEmpty()) {
            items
        } else {
            listOf(
                GalleryItem("g1", "Area Hunian Kos", "Lingkungan tenang dan bersih di Kaumanbaru, Brebes", null),
                GalleryItem("g2", "Deretan Ruko Usaha", "Akses langsung Jl. MT Haryono untuk usaha strategis", null)
            )
        }

        for ((idx, item) in displayList.withIndex()) {
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    UiKit.dp(this@HomeActivity, 210),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) marginStart = UiKit.dp(this@HomeActivity, 10)
                }
                radius = UiKit.dp(this@HomeActivity, 12).toFloat()
                cardElevation = UiKit.dp(this@HomeActivity, 1).toFloat()
                setCardBackgroundColor(ContextCompat.getColor(this@HomeActivity, R.color.white))
                strokeWidth = UiKit.dp(this@HomeActivity, 1)
                strokeColor = ContextCompat.getColor(this@HomeActivity, R.color.card_stroke)
            }

            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }

            val imgFrame = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiKit.dp(this@HomeActivity, 110)
                )
                setBackgroundResource(R.drawable.bg_kos_media_gradient)
            }
            val iv = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            ImageLoader.load(iv, item.imageUrl)
            imgFrame.addView(iv)
            box.addView(imgFrame)

            val textWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@HomeActivity, 10)
                setPadding(p, p, p, p)
            }
            textWrap.addView(TextView(this).apply {
                text = item.title
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.heading_text))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            if (item.caption.isNotBlank()) {
                textWrap.addView(TextView(this).apply {
                    text = item.caption
                    textSize = 11f
                    setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.body_text))
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, UiKit.dp(this@HomeActivity, 2), 0, 0)
                })
            }
            box.addView(textWrap)
            card.addView(box)
            containerHomeGalleries.addView(card)
        }
    }
}
