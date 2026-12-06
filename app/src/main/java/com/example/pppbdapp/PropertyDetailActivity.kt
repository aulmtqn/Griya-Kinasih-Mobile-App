package com.example.pppbdapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import com.example.pppbdapp.network.GriyaApi
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.PropertyItem
import com.example.pppbdapp.network.ReviewItem
import com.google.android.material.card.MaterialCardView

class PropertyDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROPERTY_ID = "extra_property_id"

        fun createIntent(context: Context, propertyId: String): Intent {
            return Intent(context, PropertyDetailActivity::class.java).apply {
                putExtra(EXTRA_PROPERTY_ID, propertyId)
            }
        }
    }

    private var propertyId: String = ""
    private var currentProperty: PropertyItem? = null
    private var currentPhotoIndex: Int = 0

    private lateinit var layoutLoading: View
    private lateinit var layoutNotFound: View
    private lateinit var tvNotFoundTitle: TextView
    private lateinit var tvNotFoundDesc: TextView
    private lateinit var scrollContent: View
    private lateinit var bottomBar: View

    private lateinit var tvHeaderTitle: TextView
    private lateinit var frameHero: FrameLayout
    private lateinit var ivHeroImage: ImageView
    private lateinit var tvCategoryPill: TextView
    private lateinit var tvPhotoCounter: TextView
    private lateinit var layoutPhotoControls: View

    private lateinit var tvPropName: TextView
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvAddress: TextView
    private lateinit var tvRatingSummary: TextView
    private lateinit var tvUnitInfo: TextView
    private lateinit var cardAvailabilityNotice: LinearLayout
    private lateinit var tvAvailTitle: TextView
    private lateinit var tvAvailDesc: TextView
    private lateinit var containerFacilities: LinearLayout
    private lateinit var tvDescription: TextView
    private lateinit var containerReviewsPreview: LinearLayout
    private lateinit var tvBottomPrice: TextView
    private lateinit var btnPrimaryAction: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_property_detail)

        val header = findViewById<View>(R.id.headerDetail)
        val bottomInner = findViewById<View>(R.id.bottomBookingBarInner)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.propertyDetailRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.setPadding(
                UiKit.dp(this, 16),
                bars.top + UiKit.dp(this, 10),
                UiKit.dp(this, 16),
                UiKit.dp(this, 10)
            )
            bottomInner.setPadding(
                UiKit.dp(this, 18),
                UiKit.dp(this, 12),
                UiKit.dp(this, 18),
                bars.bottom + UiKit.dp(this, 12)
            )
            insets
        }

        propertyId = intent.getStringExtra(EXTRA_PROPERTY_ID).orEmpty().trim()

        layoutLoading = findViewById(R.id.layoutDetailLoading)
        layoutNotFound = findViewById(R.id.layoutDetailNotFound)
        tvNotFoundTitle = findViewById(R.id.tvDetailNotFoundTitle)
        tvNotFoundDesc = findViewById(R.id.tvDetailNotFoundDesc)
        scrollContent = findViewById(R.id.scrollDetailContent)
        bottomBar = findViewById(R.id.bottomBookingBar)

        tvHeaderTitle = findViewById(R.id.tvDetailHeaderTitle)
        frameHero = findViewById(R.id.frameDetailHero)
        ivHeroImage = findViewById(R.id.ivDetailHeroImage)
        tvCategoryPill = findViewById(R.id.tvDetailCategoryPill)
        tvPhotoCounter = findViewById(R.id.tvDetailPhotoCounter)
        layoutPhotoControls = findViewById(R.id.layoutPhotoControls)

        tvPropName = findViewById(R.id.tvDetailPropName)
        tvStatusBadge = findViewById(R.id.tvDetailStatusBadge)
        tvAddress = findViewById(R.id.tvDetailAddress)
        tvRatingSummary = findViewById(R.id.tvDetailRatingSummary)
        tvUnitInfo = findViewById(R.id.tvDetailUnitInfo)
        cardAvailabilityNotice = findViewById(R.id.cardAvailabilityNotice)
        tvAvailTitle = findViewById(R.id.tvAvailNoticeTitle)
        tvAvailDesc = findViewById(R.id.tvAvailNoticeDesc)
        containerFacilities = findViewById(R.id.containerDetailFacilities)
        tvDescription = findViewById(R.id.tvDetailDescription)
        containerReviewsPreview = findViewById(R.id.containerDetailReviewsPreview)
        tvBottomPrice = findViewById(R.id.tvDetailBottomPrice)
        btnPrimaryAction = findViewById(R.id.btnDetailPrimaryAction)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnBackToCatalog).setOnClickListener { finish() }

        findViewById<View>(R.id.btnPrevPhoto).setOnClickListener {
            val imgs = currentProperty?.images.orEmpty()
            if (imgs.size > 1) {
                currentPhotoIndex = (currentPhotoIndex - 1 + imgs.size) % imgs.size
                updateHeroPhoto()
            }
        }
        findViewById<View>(R.id.btnNextPhoto).setOnClickListener {
            val imgs = currentProperty?.images.orEmpty()
            if (imgs.size > 1) {
                currentPhotoIndex = (currentPhotoIndex + 1) % imgs.size
                updateHeroPhoto()
            }
        }

        findViewById<View>(R.id.btnSeeAllReviews).setOnClickListener {
            val prop = currentProperty ?: return@setOnClickListener
            startActivity(PropertyReviewsActivity.createIntent(this, prop.id, prop.name))
        }

        if (propertyId.isBlank()) {
            showNotFound("Properti tidak ditemukan", "ID properti kosong atau tidak valid.")
        } else {
            loadPropertyDetail()
        }
    }

    override fun onResume() {
        super.onResume()
        if (propertyId.isNotBlank() && currentProperty != null) {
            loadPropertyDetail(silent = true)
        }
    }

    private fun loadPropertyDetail(silent: Boolean = false) {
        if (!silent) {
            layoutLoading.visibility = View.VISIBLE
            layoutNotFound.visibility = View.GONE
            scrollContent.visibility = View.GONE
            bottomBar.visibility = View.GONE
        }

        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPropertyDetailSync(ctx, propertyId) },
            onComplete = { res ->
                layoutLoading.visibility = View.GONE
                when (res) {
                    is ApiResult.Success -> {
                        currentProperty = res.data
                        bindProperty(res.data)
                        loadReviewsPreview(res.data.id)
                    }
                    is ApiResult.Error -> {
                        if (!silent) {
                            val title = if (res.code == 404) "Properti tidak ditemukan" else "Gagal memuat properti"
                            showNotFound(title, res.message)
                        }
                    }
                }
            }
        )
    }

    private fun showNotFound(title: String, desc: String) {
        tvNotFoundTitle.text = title
        tvNotFoundDesc.text = desc
        layoutNotFound.visibility = View.VISIBLE
        scrollContent.visibility = View.GONE
        bottomBar.visibility = View.GONE
    }

    private fun bindProperty(prop: PropertyItem) {
        scrollContent.visibility = View.VISIBLE
        bottomBar.visibility = View.VISIBLE

        tvHeaderTitle.text = prop.name
        frameHero.setBackgroundResource(
            if (prop.isRuko) R.drawable.bg_detail_ruko_media else R.drawable.bg_detail_kos_media
        )
        tvCategoryPill.text = prop.categoryLabel
        tvCategoryPill.setTextColor(
            ContextCompat.getColor(this, if (prop.isRuko) R.color.danger_700 else R.color.brand_800)
        )

        if (currentPhotoIndex >= prop.images.size) currentPhotoIndex = 0
        updateHeroPhoto()

        tvPropName.text = prop.name
        tvAddress.text = prop.address
        tvDescription.text = prop.description.ifBlank {
            getString(R.string.detail_desc_kos)
        }

        if (prop.reviewsCount > 0) {
            tvRatingSummary.text = "★ %.1f (%d ulasan)".format(prop.averageRating, prop.reviewsCount)
        } else {
            tvRatingSummary.text = "Belum ada ulasan"
        }
        tvUnitInfo.text = "• ${prop.availableUnits} dari ${prop.unit} unit tersedia"

        when {
            prop.isAvailable -> {
                tvStatusBadge.text = "Tersedia"
                tvStatusBadge.setBackgroundResource(R.drawable.bg_status_available_pill)
                tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.brand_800))

                cardAvailabilityNotice.setBackgroundResource(R.drawable.bg_avail_card)
                tvAvailTitle.text = "Unit Tersedia (${prop.availableUnits} unit kosong)"
                tvAvailTitle.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
                tvAvailDesc.text = getString(R.string.detail_avail_desc)

                btnPrimaryAction.text = getString(R.string.detail_btn_booking)
                btnPrimaryAction.setBackgroundResource(R.drawable.bg_btn_booking)
                btnPrimaryAction.setTextColor(ContextCompat.getColor(this, R.color.white))
                btnPrimaryAction.setOnClickListener {
                    if (UiKit.ensureAuthenticatedAndVerified(this, "melakukan booking unit")) {
                        startActivity(BookingActivity.createIntent(this, prop))
                    }
                }
            }
            prop.isMaintenance -> {
                tvStatusBadge.text = "Pemeriksaan"
                tvStatusBadge.setBackgroundResource(R.drawable.bg_status_unavailable_pill)
                tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.danger_800))

                cardAvailabilityNotice.setBackgroundResource(R.drawable.bg_unavail_card)
                tvAvailTitle.text = "Sedang Dalam Pemeriksaan Unit"
                tvAvailTitle.setTextColor(ContextCompat.getColor(this, R.color.danger_800))
                tvAvailDesc.text = getString(R.string.detail_maint_desc)

                btnPrimaryAction.text = "Tanya via WhatsApp"
                btnPrimaryAction.setBackgroundResource(R.drawable.bg_btn_outlined_brand)
                btnPrimaryAction.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
                btnPrimaryAction.setOnClickListener {
                    startActivity(Intent(this, ContactActivity::class.java))
                }
            }
            else -> {
                tvStatusBadge.text = "Penuh"
                tvStatusBadge.setBackgroundResource(R.drawable.bg_status_unavailable_pill)
                tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.danger_800))

                cardAvailabilityNotice.setBackgroundResource(R.drawable.bg_unavail_card)
                tvAvailTitle.text = "Seluruh Unit Sedang Penuh"
                tvAvailTitle.setTextColor(ContextCompat.getColor(this, R.color.danger_800))
                tvAvailDesc.text = getString(R.string.detail_unavail_desc)

                btnPrimaryAction.text = getString(R.string.detail_btn_waiting_list)
                btnPrimaryAction.setBackgroundResource(R.drawable.bg_btn_waiting_list)
                btnPrimaryAction.setTextColor(ContextCompat.getColor(this, R.color.brand_800))
                btnPrimaryAction.setOnClickListener {
                    if (UiKit.ensureAuthenticatedAndVerified(this, "mendaftar ke waiting list")) {
                        startActivity(WaitingListConfirmActivity.createIntent(this, prop))
                    }
                }
            }
        }

        tvBottomPrice.text = "${FormatUtils.rupiah(prop.price)} ${prop.periodSuffix}"

        containerFacilities.removeAllViews()
        val facs = if (prop.facilities.isNotEmpty()) {
            prop.facilities.map { it.name }
        } else {
            listOf("Wi-Fi", "Kamar Mandi Bersih", "Area Parkir")
        }
        for (facName in facs) {
            containerFacilities.addView(TextView(this).apply {
                text = "✓  $facName"
                textSize = 13f
                setTextColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.heading_text))
                setPadding(0, UiKit.dp(this@PropertyDetailActivity, 4), 0, UiKit.dp(this@PropertyDetailActivity, 4))
            })
        }
    }

    private fun updateHeroPhoto() {
        val prop = currentProperty ?: return
        val imgs = prop.images
        if (imgs.isEmpty()) {
            ivHeroImage.setImageDrawable(null)
            tvPhotoCounter.text = "Pratinjau Unit"
            layoutPhotoControls.visibility = View.GONE
            return
        }
        val item = imgs[currentPhotoIndex.coerceIn(0, imgs.lastIndex)]
        ImageLoader.load(ivHeroImage, item.imageUrl)
        tvPhotoCounter.text = "${currentPhotoIndex + 1} / ${imgs.size}"
        layoutPhotoControls.visibility = if (imgs.size > 1) View.VISIBLE else View.GONE
    }

    private fun loadReviewsPreview(propId: String) {
        GriyaApi.runAsync(
            activity = this,
            context = this,
            block = { ctx -> GriyaApi.getPropertyReviewsSync(ctx, propId, perPage = 3) },
            onComplete = { res ->
                containerReviewsPreview.removeAllViews()
                if (res is ApiResult.Success && res.data.isNotEmpty()) {
                    for ((idx, rev) in res.data.take(3).withIndex()) {
                        containerReviewsPreview.addView(buildReviewCard(rev, idx > 0))
                    }
                } else {
                    containerReviewsPreview.addView(TextView(this).apply {
                        text = "Belum ada ulasan dari penyewa sebelumnya untuk properti ini."
                        textSize = 12.5f
                        setTextColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.body_text))
                        setPadding(0, UiKit.dp(this@PropertyDetailActivity, 4), 0, UiKit.dp(this@PropertyDetailActivity, 4))
                    })
                }
            }
        )
    }

    private fun buildReviewCard(rev: ReviewItem, addTopMargin: Boolean): MaterialCardView {
        return MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (addTopMargin) topMargin = UiKit.dp(this@PropertyDetailActivity, 10)
            }
            radius = UiKit.dp(this@PropertyDetailActivity, 12).toFloat()
            cardElevation = UiKit.dp(this@PropertyDetailActivity, 1).toFloat()
            setCardBackgroundColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.white))
            strokeWidth = UiKit.dp(this@PropertyDetailActivity, 1)
            strokeColor = ContextCompat.getColor(this@PropertyDetailActivity, R.color.card_stroke)

            val box = LinearLayout(this@PropertyDetailActivity).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiKit.dp(this@PropertyDetailActivity, 12)
                setPadding(p, p, p, p)
            }

            box.addView(TextView(this@PropertyDetailActivity).apply {
                text = "${rev.userName}  •  ${FormatUtils.starsText(rev.rating)}"
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.heading_text))
            })

            box.addView(TextView(this@PropertyDetailActivity).apply {
                text = rev.comment
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.button_text))
                setPadding(0, UiKit.dp(this@PropertyDetailActivity, 4), 0, UiKit.dp(this@PropertyDetailActivity, 4))
            })

            box.addView(TextView(this@PropertyDetailActivity).apply {
                text = FormatUtils.formatDate(rev.createdAt)
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@PropertyDetailActivity, R.color.body_text))
            })

            addView(box)
        }
    }
}
