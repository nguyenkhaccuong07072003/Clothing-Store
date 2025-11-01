package vn.clothing.store

import android.Manifest
import android.app.Dialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import vn.clothing.store.activities.NotificationActivity
import vn.clothing.store.activities.ScanQrCodeActivity
import vn.clothing.store.activities.ShoppingCartActivity
import vn.clothing.store.activities.common.BaseActivity
import vn.clothing.store.databinding.ActivityMainBinding
import vn.clothing.store.databinding.PopupDebugBinding
import vn.clothing.store.fragments.HomeFragment
import vn.clothing.store.fragments.UserFragment
import vn.clothing.store.networks.ApiService.Companion.APISERVICE
import vn.clothing.store.utils.MySharedPreferences

class MainActivity : BaseActivity() {
    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    override val layoutView: View
        get() = binding.root

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.body_container, HomeFragment())
                .commit()
        }
    }

    override fun initView() {
        window.statusBarColor = ContextCompat.getColor(this, R.color.background)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        // Dòng này giờ đây hoàn toàn an toàn để bỏ comment
        if(BuildConfig.DEBUG){
            //checkData()
        }

        Glide.with(this).load(R.drawable.scan_qr).into(binding.btnScanQr)

        binding.bottomNavigation.setOnNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.home -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.body_container, HomeFragment())
                        .commit()
                    return@setOnNavigationItemSelectedListener true
                }

                R.id.shopping_cart -> {
                    val intent = Intent(this@MainActivity, ShoppingCartActivity::class.java)
                    startActivity(intent)
                    return@setOnNavigationItemSelectedListener false
                }

                R.id.notification -> {
                    startActivity(Intent(this, NotificationActivity::class.java))
                    return@setOnNavigationItemSelectedListener false
                }

                R.id.user -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.body_container, UserFragment())
                        .commit()
                    return@setOnNavigationItemSelectedListener true
                }

                else -> { return@setOnNavigationItemSelectedListener false}
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun populateData() {
        requestPermission(arrayListOf(Manifest.permission.POST_NOTIFICATIONS)){}
    }

    override fun setListener() {
        binding.btnScanQr.setOnClickListener {
            val intent = Intent(this@MainActivity, ScanQrCodeActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
    }

    private fun checkData() {
        val url = MySharedPreferences.getStringValues(this, MySharedPreferences.PREF_KEY_URL)
        if (url.isNullOrEmpty()) {
            // Nếu không có URL, hiển thị dialog để người dùng nhập
            showDialogDebug()
        } else {
            // Nếu đã có URL, thiết lập nó cho ApiService
            APISERVICE.setBaseUrl(url)
        }
    }

    private fun showDialogDebug() {
        // Kiểm tra này đảm bảo dialog không hiện lại nếu URL vừa được set
        val url = MySharedPreferences.getStringValues(this, MySharedPreferences.PREF_KEY_URL)
        if (!url.isNullOrEmpty()) return

        val dialog = Dialog(this, R.style.Theme_Dialog).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.let {
                it.setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                )
                it.setBackgroundDrawableResource(R.color.transparent)
            }
        }

        val bindingDialog = PopupDebugBinding.inflate(LayoutInflater.from(this))
        dialog.setContentView(bindingDialog.root)

        bindingDialog.btnConfirm.setOnClickListener {
            val inputUrl = bindingDialog.edtUrl.text.toString()
            if (inputUrl.isEmpty()) {
                bindingDialog.edtUrl.error = "Vui lòng nhập URL"
                return@setOnClickListener
            }
            // Thiết lập URL và lưu lại
            APISERVICE.setBaseUrl(inputUrl)
            MySharedPreferences.setStringValue(this, MySharedPreferences.PREF_KEY_URL, inputUrl)
            dialog.dismiss()
        }

        dialog.setCancelable(false)
        dialog.show()
    }
}
