package com.example.pppbdapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.adapter.FeaturedPropertyAdapter
import com.example.pppbdapp.adapter.GalleryAdapter
import com.example.pppbdapp.adapter.GridSpaceItemDecoration
import com.example.pppbdapp.adapter.HorizontalSpaceItemDecoration
import com.example.pppbdapp.network.ApiResult
import com.example.pppbdapp.network.GalleryItem
import com.example.pppbdapp.network.GriyaApi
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
    private lateinit var rvFeaturedProperties: RecyclerView
    private lateinit var featuredAdapter: FeaturedPropertyAdapter
    private lateinit var sectionHomeGallery: View
    private lateinit var rvHomeGalleries: RecyclerView
    private lateinit var galleryAdapter: GalleryAdapter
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
        rvFeaturedProperties = findViewById(R.id.rvFeaturedProperties)
        sectionHomeGallery = findViewById(R.id.sectionHomeGallery)
        rvHomeGalleries = findViewById(R.id.rvHomeGalleries)
        tvHomeAddressSummary = findViewById(R.id.tvHomeAddressSummary)

        featuredAdapter = FeaturedPropertyAdapter { prop ->
            startActivity(PropertyDetailActivity.createIntent(this, prop.id))
        }
        rvFeaturedProperties.layoutManager = GridLayoutManager(this, 2)
        rvFeaturedProperties.adapter = featuredAdapter
        rvFeaturedProperties.isNestedScrollingEnabled = false
        rvFeaturedProperties.addItemDecoration(GridSpaceItemDecoration(2, UiKit.dp(this, 12)))

        galleryAdapter = GalleryAdapter()
        rvHomeGalleries.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvHomeGalleries.adapter = galleryAdapter
        rvHomeGalleries.isNestedScrollingEnabled = false
        rvHomeGalleries.addItemDecoration(HorizontalSpaceItemDecoration(UiKit.dp(this, 10)))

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
        rvFeaturedProperties.visibility = View.GONE
        featuredAdapter.submitList(emptyList())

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
                            rvFeaturedProperties.visibility = View.GONE
                        } else {
                            tvHomeEmpty.visibility = View.GONE
                            rvFeaturedProperties.visibility = View.VISIBLE
                            featuredAdapter.submitList(items)
                        }
                    }
                    is ApiResult.Error -> {
                        tvHomeErrorMsg.text = res.message
                        layoutHomeError.visibility = View.VISIBLE
                        rvFeaturedProperties.visibility = View.GONE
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

    private fun renderGalleries(items: List<GalleryItem>) {
        val displayList = if (items.isNotEmpty()) {
            items
        } else {
            listOf(
                GalleryItem("g1", "Area Hunian Kos", "Lingkungan tenang dan bersih di Kaumanbaru, Brebes", null),
                GalleryItem("g2", "Deretan Ruko Usaha", "Akses langsung Jl. MT Haryono untuk usaha strategis", null)
            )
        }
        galleryAdapter.submitList(displayList)
    }
}
