package com.example.memo_list_client

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.memo_list_client.ui.theme.MemolistclientTheme

class MainActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemolistclientTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    WebDisplay(getString(R.string.server_addr))
                }
            }
        }

    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebDisplay(url: String) {
    // 使用 remember 记住 WebView 实例，避免重组（Recomposition）时重复创建
    var webView: WebView? by remember { mutableStateOf(null) }
    var canGoBackState by remember { mutableStateOf(false) }

    // 2. 处理物理返回键逻辑
    // 如果网页可以后退，点击返回键会执行 webView.goBack()，否则执行系统默认退出
    BackHandler(enabled = canGoBackState) {
        webView?.goBack()
    }

    // 3. 使用 AndroidView 桥接原生 WebView 组件
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding(),
        factory = { context ->
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true) // 允许使用 Cookie

            // factory 只在第一次创建时运行
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                // 配置 WebView 设置
                webViewClient = object : WebViewClient() {
                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        // 历史记录变化时也更新一下状态
                        canGoBackState = view?.canGoBack() ?: false
                    }
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // 每当网页加载完成，更新 Compose 的状态
                        canGoBackState = view?.canGoBack() ?: false
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    // 拦截 JS 的 alert() 弹窗
                    override fun onJsAlert(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        // 使用 Android 原生的 AlertDialog 来显示网页的消息
                        AlertDialog.Builder(context)
                            .setMessage(message)
                            .setPositiveButton("确定") { _, _ ->
                                // 必须调用 result?.confirm()，否则 JS 线程会被挂起，网页会卡死
                                result?.confirm()
                            }
                            .setCancelable(false)
                            .show()

                        // 返回 true 表示我们已经处理了这个弹窗
                        return true
                    }

                    override fun onJsPrompt(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        defaultValue: String?,
                        result: JsPromptResult?
                    ): Boolean {
                        // 1. 创建一个输入框
                        val input = EditText(context).apply {
                            // 设置初始默认值（网页传过来的默认文本）
                            setText(defaultValue)
                        }

                        // 2. 构造原生对话框
                        AlertDialog.Builder(context)
                            .setMessage(message) // 网页显示的提示文字
                            .setView(input)      // 将输入框放入对话框中
                            .setPositiveButton("确定") { _, _ ->
                                // 3. 将用户输入的内容传回给网页
                                result?.confirm(input.text.toString())
                            }
                            .setNegativeButton("取消") { _, _ ->
                                // 4. 用户取消，必须告诉 JS 引擎取消了
                                result?.cancel()
                            }
                            .setOnCancelListener { result?.cancel() }
                            .setCancelable(false)
                            .show()

                        return true
                    }
                }
                settings.apply {
                    javaScriptEnabled = true      // 启用 JS
                    domStorageEnabled = true     // 启用 DOM 存储
                    loadWithOverviewMode = true
                    useWideViewPort = true
                }

                isFocusable = true
                isFocusableInTouchMode = true

                loadUrl(url)
                // 将创建好的实例赋值给变量，供 BackHandler 使用
                webView = this
            }
        },
        update = {
            // it.loadUrl(url)
        },
        onRelease = {
            // 当组件被销毁时，释放资源
            it.destroy()
        }
    )
}