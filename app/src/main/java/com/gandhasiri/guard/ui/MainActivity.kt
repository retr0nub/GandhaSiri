package com.gandhasiri.guard.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.gandhasiri.guard.R
import com.gandhasiri.guard.data.AppDatabase
import com.gandhasiri.guard.data.Tree
import com.gandhasiri.guard.databinding.ActivityMainBinding
import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var treeAdapter: TreeAdapter
    private val database by lazy { AppDatabase.getDatabase(this) }
    private var pendingAlertAfterPermission = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted && pendingAlertAfterPermission) {
            showPanicNotification()
        } else if (!isGranted && pendingAlertAfterPermission) {
            Toast.makeText(this, "Notification permission is needed for alerts.", Toast.LENGTH_SHORT).show()
        }
        pendingAlertAfterPermission = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        createNotificationChannel()
        requestNotificationPermissionIfNeeded()
        setupRecyclerView()
        setupChart(emptyList())
        setupActions()
        observeTrees()
    }

    private fun setupRecyclerView() {
        treeAdapter = TreeAdapter { tree ->
            shareTreeRecord(tree)
        }
        binding.treeRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.treeRecyclerView.adapter = treeAdapter
    }

    private fun setupActions() {
        binding.registerButton.setOnClickListener {
            startActivity(Intent(this, RegisterTreeActivity::class.java))
        }

        binding.panicButton.setOnClickListener {
            if (canPostNotifications()) {
                showPanicNotification()
            } else {
                pendingAlertAfterPermission = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private fun observeTrees() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                database.treeDao().getAllTrees().collect { trees ->
                    treeAdapter.submitList(trees)
                    updateDashboardStats(trees)
                    setupChart(trees)
                    binding.emptyStateText.visibility = if (trees.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun updateDashboardStats(trees: List<Tree>) {
        binding.treeCountText.text = trees.size.toString()
        binding.matureCountText.text = trees.count {
            Tree.calculateMaturity(it.age, it.girth) == "Mature Tree"
        }.toString()
        binding.gpsCountText.text = trees.count {
            it.latitude != 0.0 || it.longitude != 0.0
        }.toString()
    }

    private fun setupChart(trees: List<Tree>) {
        val chart = binding.growthChart
        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.setNoDataText("Register trees to see breadth growth.")
        chart.setNoDataTextColor(ContextCompat.getColor(this, R.color.muted_text))
        chart.setTouchEnabled(true)
        chart.setPinchZoom(false)
        chart.setScaleEnabled(false)
        chart.setDrawGridBackground(false)
        chart.extraBottomOffset = 8f

        chart.axisRight.isEnabled = false
        chart.axisLeft.axisMinimum = 0f
        chart.axisLeft.textColor = ContextCompat.getColor(this, R.color.muted_text)
        chart.axisLeft.gridColor = Color.argb(35, 74, 51, 39)
        chart.axisLeft.axisLineColor = Color.TRANSPARENT

        chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
        chart.xAxis.granularity = 1f
        chart.xAxis.textColor = ContextCompat.getColor(this, R.color.muted_text)
        chart.xAxis.gridColor = Color.TRANSPARENT
        chart.xAxis.axisLineColor = Color.TRANSPARENT
        chart.xAxis.valueFormatter = object : ValueFormatter() {
            override fun getAxisLabel(value: Float, axis: AxisBase?): String {
                val year = value.toInt()
                return if (year > 0) "Year $year" else ""
            }
        }

        val entries = buildGrowthEntries(trees)
        if (entries.isEmpty()) {
            chart.clear()
            chart.invalidate()
            return
        }

        val dataSet = LineDataSet(entries, "Breadth Growth").apply {
            color = ContextCompat.getColor(this@MainActivity, R.color.forest_500)
            lineWidth = 3f
            mode = LineDataSet.Mode.CUBIC_BEZIER
            cubicIntensity = 0.18f
            setDrawCircles(true)
            circleRadius = 4f
            setCircleColor(ContextCompat.getColor(this@MainActivity, R.color.sandalwood_500))
            setDrawCircleHole(false)
            setDrawValues(false)
            setDrawFilled(true)
            fillColor = ContextCompat.getColor(this@MainActivity, R.color.leaf_100)
            fillAlpha = 120
            highLightColor = ContextCompat.getColor(this@MainActivity, R.color.sandalwood_500)
        }

        chart.data = LineData(dataSet)
        chart.xAxis.labelCount = entries.size.coerceAtMost(5)
        chart.animateX(700)
        chart.invalidate()
    }

    private fun buildGrowthEntries(trees: List<Tree>): List<Entry> {
        val maxAge = trees.maxOfOrNull { max(it.age, 1) } ?: return emptyList()
        if (trees.isEmpty()) return emptyList()

        return (1..maxAge).mapNotNull { year ->
            val estimatedBreadths = trees.mapNotNull { tree ->
                if (tree.age >= year && tree.age > 0) {
                    (tree.girth / tree.age) * year
                } else {
                    null
                }
            }

            if (estimatedBreadths.isEmpty()) {
                null
            } else {
                Entry(year.toFloat(), estimatedBreadths.average().toFloat())
            }
        }
    }

    private fun shareTreeRecord(tree: Tree) {
        val maturityStatus = Tree.calculateMaturity(tree.age, tree.girth)
        val mapsLink = String.format(
            Locale.US,
            "https://maps.google.com/?q=%.6f,%.6f",
            tree.latitude,
            tree.longitude
        )
        val report = """
            GandhaSiri Tree Record

            Tree ID: ${tree.treeId}
            Age: ${tree.age} years
            Breadth: ${String.format(Locale.US, "%.1f", tree.girth)} cm
            Maturity Status: $maturityStatus
            GPS: ${String.format(Locale.US, "%.6f, %.6f", tree.latitude, tree.longitude)}
            Map Link: $mapsLink
            Photo Path: ${tree.photoPath}

            This record was generated by GandhaSiri - Sandalwood Farmer's Guard.
        """.trimIndent()

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GandhaSiri Tree Record - ${tree.treeId}")
            putExtra(Intent.EXTRA_TEXT, report)
        }

        startActivity(Intent.createChooser(shareIntent, "Share tree record"))
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (!canPostNotifications() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SECURITY_CHANNEL_ID,
                "Security Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority sandalwood security alerts"
                enableVibration(true)
            }

            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showPanicNotification() {
        if (!canPostNotifications()) {
            pendingAlertAfterPermission = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            return
        }

        val notification = NotificationCompat.Builder(this, SECURITY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_warning_24)
            .setContentTitle("\uD83D\uDEA8 Security Alert")
            .setContentText("\uD83D\uDEA8 Suspicious activity detected near your sandalwood trees!")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("\uD83D\uDEA8 Suspicious activity detected near your sandalwood trees!")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(SECURITY_NOTIFICATION_ID, notification)
            Toast.makeText(this, "Security alert sent.", Toast.LENGTH_SHORT).show()
        } catch (securityException: SecurityException) {
            Toast.makeText(this, "Notification permission is required.", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val SECURITY_CHANNEL_ID = "gandhasiri_security_alerts"
        private const val SECURITY_NOTIFICATION_ID = 1001
    }
}
