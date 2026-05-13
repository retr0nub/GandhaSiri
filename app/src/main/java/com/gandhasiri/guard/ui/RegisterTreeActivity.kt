package com.gandhasiri.guard.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.gandhasiri.guard.data.AppDatabase
import com.gandhasiri.guard.data.Tree
import com.gandhasiri.guard.databinding.ActivityRegisterTreeBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class RegisterTreeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterTreeBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val database by lazy { AppDatabase.getDatabase(this) }

    private var currentPhotoPath: String? = null
    private var currentPhotoUri: Uri? = null
    private var capturedLatitude: Double? = null
    private var capturedLongitude: Double? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
        } else {
            Toast.makeText(this, "Camera permission is needed to capture tree photos.", Toast.LENGTH_SHORT).show()
        }
    }

    private val photoResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val photoPath = currentPhotoPath
        if (result.resultCode == RESULT_OK && photoPath != null) {
            binding.photoPreview.setPadding(0, 0, 0, 0)
            binding.photoPreview.setImageBitmap(BitmapFactory.decodeFile(photoPath))
        } else {
            currentPhotoPath?.let { File(it).delete() }
            currentPhotoPath = null
            currentPhotoUri = null
        }
    }

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            savePickedImage(uri)
        } else {
            Toast.makeText(this, "No image selected.", Toast.LENGTH_SHORT).show()
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            fetchCurrentLocation()
        } else {
            Toast.makeText(this, "Location permission is needed for GPS tagging.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterTreeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        binding.registerToolbar.setNavigationOnClickListener { finish() }
        binding.capturePhotoButton.setOnClickListener { requestCameraAndOpen() }
        binding.fetchLocationButton.setOnClickListener { requestLocationAndFetch() }
        binding.saveTreeButton.setOnClickListener { saveTree() }
    }

    private fun requestCameraAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun openCamera() {
        val photoFile = createImageFile()
        val photoUri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            photoFile
        )

        currentPhotoPath = photoFile.absolutePath
        currentPhotoUri = photoUri

        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
            clipData = ClipData.newRawUri("Tree photo", photoUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }

        if (cameraIntent.resolveActivity(packageManager) != null) {
            photoResultLauncher.launch(cameraIntent)
        } else {
            photoFile.delete()
            currentPhotoPath = null
            currentPhotoUri = null
            Toast.makeText(this, "No camera app found. Select a tree photo instead.", Toast.LENGTH_SHORT).show()
            imagePickerLauncher.launch("image/*")
        }
    }

    private fun createImageFile(): File {
        val photoDirectory = File(filesDir, "tree_photos").apply {
            if (!exists()) mkdirs()
        }
        return File.createTempFile(
            "tree_${System.currentTimeMillis()}_",
            ".jpg",
            photoDirectory
        )
    }

    private fun savePickedImage(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val savedFile = createImageFile()
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    savedFile.outputStream().use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                } ?: error("Unable to open selected image")

                currentPhotoPath = savedFile.absolutePath
                currentPhotoUri = Uri.fromFile(savedFile)

                withContext(Dispatchers.Main) {
                    binding.photoPreview.setPadding(0, 0, 0, 0)
                    binding.photoPreview.setImageBitmap(BitmapFactory.decodeFile(savedFile.absolutePath))
                    Toast.makeText(this@RegisterTreeActivity, "Tree photo added.", Toast.LENGTH_SHORT).show()
                }
            } catch (exception: Exception) {
                savedFile.delete()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@RegisterTreeActivity, "Unable to add selected image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun requestLocationAndFetch() {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchCurrentLocation() {
        binding.fetchLocationButton.isEnabled = false
        binding.fetchLocationButton.text = "Getting GPS..."

        val cancellationTokenSource = CancellationTokenSource()
        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        ).addOnSuccessListener { location ->
            if (location != null) {
                setLocation(location.latitude, location.longitude)
            } else {
                fetchLastKnownLocation()
            }
        }.addOnFailureListener {
            fetchLastKnownLocation()
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchLastKnownLocation() {
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location ->
                if (location != null) {
                    setLocation(location.latitude, location.longitude)
                } else {
                    Toast.makeText(this, "Unable to get GPS. Please try outdoors.", Toast.LENGTH_SHORT).show()
                }
                resetLocationButton()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Unable to get GPS. Please try again.", Toast.LENGTH_SHORT).show()
                resetLocationButton()
            }
    }

    private fun setLocation(latitude: Double, longitude: Double) {
        capturedLatitude = latitude
        capturedLongitude = longitude
        binding.locationText.text = String.format(
            Locale.getDefault(),
            "GPS captured\nLat: %.6f\nLng: %.6f",
            latitude,
            longitude
        )
        resetLocationButton()
    }

    private fun resetLocationButton() {
        binding.fetchLocationButton.isEnabled = true
        binding.fetchLocationButton.text = "Refresh GPS Location"
    }

    private fun saveTree() {
        val age = binding.ageInput.text?.toString()?.trim()?.toIntOrNull()
        val breadth = binding.girthInput.text?.toString()?.trim()?.toFloatOrNull()
        val latitude = capturedLatitude
        val longitude = capturedLongitude

        when {
            latitude == null || longitude == null -> {
                Toast.makeText(this, "Please capture the GPS location.", Toast.LENGTH_SHORT).show()
                return
            }
            age == null || age <= 0 -> {
                binding.ageInput.error = "Enter a valid age"
                return
            }
            breadth == null || breadth <= 0f -> {
                binding.girthInput.error = "Enter a valid breadth"
                return
            }
        }

        binding.saveTreeButton.isEnabled = false
        lifecycleScope.launch(Dispatchers.IO) {
            val photoPath = currentPhotoPath ?: createSampleTreePhoto()
            val tree = Tree(
                treeId = generateTreeId(),
                age = age,
                girth = breadth,
                latitude = latitude,
                longitude = longitude,
                photoPath = photoPath
            )

            database.treeDao().insertTree(tree)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@RegisterTreeActivity, "Tree registered securely.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun createSampleTreePhoto(): String {
        val file = createImageFile()
        val bitmap = Bitmap.createBitmap(900, 620, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(248, 238, 220))

        paint.color = Color.rgb(221, 236, 203)
        canvas.drawRoundRect(RectF(50f, 55f, 850f, 565f), 44f, 44f, paint)

        paint.color = Color.rgb(138, 89, 45)
        canvas.drawRoundRect(RectF(410f, 275f, 490f, 515f), 18f, 18f, paint)

        paint.color = Color.rgb(63, 111, 69)
        canvas.drawOval(RectF(270f, 155f, 475f, 385f), paint)
        canvas.drawOval(RectF(425f, 155f, 630f, 385f), paint)
        canvas.drawOval(RectF(325f, 75f, 575f, 330f), paint)

        paint.color = Color.rgb(37, 71, 46)
        canvas.drawRoundRect(RectF(320f, 505f, 580f, 545f), 20f, 20f, paint)

        file.outputStream().use { outputStream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, outputStream)
        }
        bitmap.recycle()

        return file.absolutePath
    }

    private fun generateTreeId(): String {
        val timestamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date())
        val suffix = Random.nextInt(100, 999)
        return "GS-$timestamp-$suffix"
    }
}
