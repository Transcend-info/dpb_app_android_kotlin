package com.transcend.bcr.support

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri.encode
import android.os.*
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Base64.encode
import android.util.DisplayMetrics
import android.util.Log
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.BuildConfig
import com.transcend.bcr.home.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.*
import javax.net.ssl.HttpsURLConnection
import kotlin.collections.HashMap
import kotlin.jvm.Throws
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.SDKUtils
import com.transcend.bcr.utils.VersionUtils
import org.json.JSONObject
import java.net.URLEncoder.encode
import jcifs.util.Base64

class FeedbackFragment : Fragment() {
    private var text_name: TextView? = null
    private var text_email: TextView? = null
    private var mTextCategory: TextView? = null
    private var mTextFeature: TextView? = null
    private var mTextDevice: TextView? = null
    private var mTextDpModel: TextView? = null
    private var mTextFwVer: TextView? = null
    private var text_sn: TextView? = null
    private var text_message: TextView? = null
    private var input_name: EditText? = null
    private var input_email: EditText? = null
    private var input_sn: EditText? = null
    private var input_message: EditText? = null
    private var mInputDpbModel: EditText? = null
    private var mInputFwVer: EditText? = null
    private var mSpinnerCategory: Spinner? = null
    private var mSpinnerFeature: Spinner? = null
    private var mSpinnerDevice: Spinner? = null
    private var sn_info: ImageView? = null
    private var send: Button? = null
    private var mProgressBar: View? = null
    private var mWo = ""
    private var mRegion = "Taiwan"
    private var mISOCode = "TW"
    private val mDeviceMap = HashMap<String, List<String>?>() // Value type : <model, fwVer, WO>
    private var commandLogs = ""
    private var mainScope = CoroutineScope(Dispatchers.Main)

    private val DEFAULT_DPB_KEY_SERVICE_TYPE = "14"
    private val DEFAULT_DPB_SERVICE_CATEGORY = "375"
    private val DEFAULT_KEY_SERVICE_TYPE = "15"
    private val DEFAULT_SERVICE_CATEGORY = "384"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context?.let { Firebase.logScreenView(it, "Feedback") }
        (activity as MainActivity).toolbarTitle?.text = resources.getString(R.string.feedback)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_feedback, container, false) as RelativeLayout
        text_name = root.findViewById(R.id.text_name)
        text_email = root.findViewById(R.id.text_email)
        mTextCategory = root.findViewById(R.id.text_category)
        mTextFeature = root.findViewById(R.id.text_feature)
        mTextDevice = root.findViewById(R.id.text_device)
        mTextDpModel = root.findViewById(R.id.text_drive_pro_model)
        mTextFwVer = root.findViewById(R.id.text_fw_ver)
        text_sn = root.findViewById(R.id.text_sn_number)
        text_message = root.findViewById(R.id.text_message)
        input_name = root.findViewById(R.id.input_name)
        input_email = root.findViewById(R.id.input_email)
        input_sn = root.findViewById(R.id.input_sn)
        input_message = root.findViewById(R.id.input_message)
        mInputDpbModel = root.findViewById(R.id.input_drive_pro_model)
        mInputFwVer = root.findViewById(R.id.input_fw_ver)
        input_name?.onFocusChangeListener = MyFocusChangeListener(input_name as View)
        input_email?.onFocusChangeListener = MyFocusChangeListener(input_email as View)
        input_message?.onFocusChangeListener = MyFocusChangeListener(input_message as View)
        mInputDpbModel?.onFocusChangeListener = MyFocusChangeListener(mInputDpbModel as View)
        mInputFwVer?.onFocusChangeListener = MyFocusChangeListener(mInputFwVer as View)
        input_sn?.onFocusChangeListener = MyFocusChangeListener(input_sn as View)
        input_name?.addTextChangedListener(MyTextWatcher(input_name))
        input_email?.addTextChangedListener(MyTextWatcher(input_email))
        input_message?.addTextChangedListener(MyTextWatcher(input_message))
        mInputDpbModel?.addTextChangedListener(MyTextWatcher(mInputDpbModel))
        mInputFwVer?.addTextChangedListener(MyTextWatcher(mInputFwVer))
        input_sn?.addTextChangedListener(SerialNumberWatcher(input_sn))
        mSpinnerCategory = root.findViewById(R.id.spinner_category)
        if (context != null) {
            mSpinnerCategory?.adapter = ArrayAdapter(
                requireContext(),
                R.layout.support_simple_spinner_dropdown_item,
                categoryItems
            )
        }
        mSpinnerCategory?.setSelection(0)
        mSpinnerCategory?.onItemSelectedListener = SpinnerCategorySelectedListener()
        mSpinnerFeature = root.findViewById(R.id.spinner_feature)
        mSpinnerCategory?.selectedItemPosition?.let { updateFeatureContent(it) }
        initSpinnerDeviceMap()
        mSpinnerDevice = root.findViewById(R.id.spinner_device)
        if (context != null) {
            mSpinnerDevice?.adapter = ArrayAdapter(
                requireContext(),
                R.layout.support_simple_spinner_dropdown_item,
                deviceItems
            )
        }

        mSpinnerDevice?.setSelection(0)
        mSpinnerDevice?.onItemSelectedListener = SpinnerDeviceSelectedListener()
        sn_info = root.findViewById(R.id.sn_info)
        sn_info?.setOnClickListener {
            ProductInfoFragment().show(requireActivity().supportFragmentManager, "")
        }

        val bundle = arguments
        if (bundle != null) {
            var name = arguments?.getString(FEEDBACK_NAME)
            val email = arguments?.getString(FEEDBACK_MAIL)
            val sn_text = arguments?.getString(FEEDBACK_SN)
            if ((name == null || name.isEmpty()) && email != null && email.contains("@")) {
                name = email.split("@").toTypedArray()[0]
            }
            input_name?.setText(name)
            input_email?.setText(email)
            input_sn?.setText(sn_text)
            if (sn_text != null && sn_text.isNotEmpty()) {
                if (isValidSerialNumber(false)) {
                    input_sn?.isEnabled = false
                    context?.resources?.apply {
                        this.getColor(R.color.c_04)
                    }
                    sn_info?.visibility = View.GONE
                }
            }
        }
        send = root.findViewById(R.id.btn_send)
        send?.setOnClickListener {sendFeedback()}
        enableSendBtn(false)
        mProgressBar = root.findViewById(R.id.feedback_progress_bar)
        adjustUI()
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                findNavController().navigate(R.id.nav_history)
            }
        })
        saveLog()
    }

    private fun saveLog() {
        mProgressBar?.visibility = View.VISIBLE
        val coroutineScopeIO = CoroutineScope(Dispatchers.IO)
        coroutineScopeIO.launch {
            (activity as MainActivity).writeLog()
            commandLogs = (activity as MainActivity).getLog()
        }
        mProgressBar?.visibility = View.INVISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        context?.let { NetworkUtils.bindToNetwork(it, ConnectivityManager.TYPE_WIFI) }
    }

    private fun adjustUI() {
        var height = convertPixelToDp(98f).toInt()
        text_name?.layoutParams?.height = height
        text_email?.layoutParams?.height = height
        mTextCategory?.layoutParams?.height = height
        mTextFeature?.layoutParams?.height = height
        mTextDevice?.layoutParams?.height = height
        mTextDpModel?.layoutParams?.height = height
        mTextFwVer?.layoutParams?.height = height
        text_sn?.layoutParams?.height = height
        text_message?.layoutParams?.height = height
        context?.resources?.apply {
            text_name?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            text_email?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            mTextCategory?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            mTextFeature?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            mTextDevice?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            mTextDpModel?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            mTextFwVer?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            text_sn?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
            text_message?.setTextColor(ContextCompat.getColor(requireContext(),R.color.c_02))
        }
        var size = convertPtToSp(28f)
        text_name?.textSize = size
        text_email?.textSize = size
        mTextCategory?.textSize = size
        mTextFeature?.textSize = size
        mTextDevice?.textSize = size
        mTextDpModel?.textSize = size
        mTextFwVer?.textSize = size
        text_sn?.textSize = size
        text_message?.textSize = size
        height = convertPixelToDp(80f).toInt()
        input_name?.layoutParams?.height = height
        input_email?.layoutParams?.height = height
        input_sn?.layoutParams?.height = height
        mInputDpbModel?.layoutParams?.height = height
        mInputFwVer?.layoutParams?.height = height
        val px38 = convertPixelToDp(38f).toInt()
        val px20 = convertPixelToDp(20f).toInt()
        val px12 = convertPixelToDp(12f).toInt()
        text_name?.setPadding(px38, 0, 0, px12)
        text_email?.setPadding(px38, 0, 0, px12)
        mTextCategory?.setPadding(px38, 0, 0, px12)
        mTextFeature?.setPadding(px38, 0, 0, px12)
        mTextDevice?.setPadding(px38, 0, 0, px12)
        mTextDpModel?.setPadding(px38, 0, 0, px12)
        mTextFwVer?.setPadding(px38, 0, 0, px12)
        text_sn?.setPadding(px38, 0, 0, px12)
        text_message?.setPadding(px38, 0, 0, px12)
        input_name?.setPadding(px38, 0, px38, 0)
        input_email?.setPadding(px38, 0, px38, 0)
        input_sn?.setPadding(px38, 0, px38, 0)
        input_message?.setPadding(px38, 0, px38, 0)
        mSpinnerCategory?.setPadding(px20, 0, px20, 0)
        mSpinnerFeature?.setPadding(px20, 0, px20, 0)
        mSpinnerDevice?.setPadding(px20, 0, px20, 0)
        mInputDpbModel?.setPadding(px38, 0, px38, 0)
        mInputFwVer?.setPadding(px38, convertPixelToDp(24f).toInt(), px38, 0)
        size = convertPtToSp(36f)
        input_name?.textSize = size
        input_email?.textSize = size
        input_sn?.textSize = size
        input_message?.textSize = size
        mInputDpbModel?.textSize = size
        mInputFwVer?.textSize = size
        sn_info?.setPadding(px12, 0, px12, convertPixelToDp(5f).toInt())
    }

    private fun sendFeedback() {
        if (isInputValid) {
            mProgressBar?.visibility = View.VISIBLE
            sendRequest(
                configurePostRequest(CATEGORY_LIST_URL),
                null,
                ID_GET_CATEGORY_LIST
            )
        }
    }

    private fun enableSendBtn(enable: Boolean) {
        send?.isEnabled = enable
        send?.background = ResourcesCompat.getDrawable(resources, R.drawable.btn_red, null)
    }

    private val isInputValid: Boolean
        private get() = isValidName && isValidEmail && isValidSerialNumber(true) && isValidMessage

    private val isValidName: Boolean
        private get() {
            val name = input_name?.text.toString().trim { it <= ' ' }
            return !TextUtils.isEmpty(name)
        }

    private val isValidEmail: Boolean
        private get() {
            val email = input_email?.text.toString().trim { it <= ' ' }
            return !TextUtils.isEmpty(email) && Patterns.EMAIL_ADDRESS.matcher(email).matches()
        }

    private val isValidMessage: Boolean
        private get() {
            val message = input_message?.text.toString().trim { it <= ' ' }
            return !TextUtils.isEmpty(message)
        }

    private fun isValidSerialNumber(showDialog: Boolean): Boolean {
        val sn = input_sn?.text.toString().trim { it <= ' ' }
        val original_sn = sn.replace("-".toRegex(), "")
        if (original_sn.isEmpty()) return true
        return if (original_sn.length != 10) {
            if (showDialog) {
                if (activity != null) {
                    val dialog = AlertDialog.Builder(requireActivity())
                    dialog?.setTitle(requireActivity().resources.getString(R.string.framework_error))
                    dialog?.setMessage(requireActivity().resources.getString(R.string.framework_invalid_sn))
                    dialog?.setPositiveButton(requireActivity().getString(R.string.framework_confirm)) { _, _ -> }
                    dialog?.setCancelable(true)
                }
            }
            false
        } else {
            true
        }
    }

    private fun configurePostRequest(requestUrl: String): HttpURLConnection? {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(requestUrl)
            conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn?.setRequestProperty("content-type", "application/json")
            conn.doOutput = true
            conn.readTimeout = Time.TIMEOUT_FEEDBACK_POST
            conn.connectTimeout = Time.TIMEOUT_FEEDBACK_POST
        } catch (e: Exception) {
            Log.d(TAG, "HttpURLConnection========================================================================")
            e.printStackTrace()
            doErrorHandling()
            Log.d(TAG, "HttpURLConnection========================================================================")
        }
        return conn
    }

    private fun doErrorHandling() {
        val msg = Message()
        msg.what = ID_ERROR_HANDLING
        mHandler.sendMessage(msg)
    }

    private fun sendRequest(
        connection: HttpURLConnection?,
        jsonData: String?,
        messageId: Int
    ) {
        if (connection == null) {
            return
        }
        Thread(Runnable {
            val msg = Message()
            try {
                val out = connection.outputStream
                if (jsonData != null) {
                    out.write(jsonData.toByteArray())
                }
                out.flush()
                out.close()
                val responseCode = connection.responseCode
                Log.d(TAG, "param: $jsonData")
                Log.d(
                    TAG,
                    "responseCode: $responseCode"
                )
                if (responseCode == HttpsURLConnection.HTTP_OK) {
                    val result = getResponseResult(connection)
                    Log.d(TAG, "response result: $result")
                    if (messageId == ID_GET_CATEGORY_LIST && !parserCategoryData(msg, result)) {
                        doErrorHandling()
                        return@Runnable
                    }
                    msg.what = messageId
                    mHandler.sendMessage(msg)
                }
            } catch (e: IOException) {
                Log.d(TAG, "IOException========================================================================")
                e.printStackTrace()
                doErrorHandling()
                Log.d(TAG, "IOException========================================================================")
            }
        }).start()
    }

    private fun parserCategoryData(msg: Message, responseData: String?): Boolean {
        //Parser response data to get two values: CType, WebCatNo
        val mKeys: MutableMap<String, String> = HashMap()
        mKeys[XML_PARSER_TYPE] = KEY_SERVICE_TYPE
        mKeys[XML_PARSER_CATEGORY] = KEY_SERVICE_CATEGORY
        val data = Bundle()
        if (responseData != null) {
            val factory: XmlPullParserFactory
            try {
                factory = XmlPullParserFactory.newInstance()
                factory.isNamespaceAware = true
                val parser = factory.newPullParser()
                parser.setInput(StringReader(responseData))
                var eventType = parser.eventType
                var curTagName: String? = null
                var startAdd = false
                do {
                    val tagName = parser.name
                    if (eventType == XmlPullParser.START_TAG) {
                        curTagName = tagName
                    } else if (eventType == XmlPullParser.TEXT) {
                        if (curTagName != null) {
                            val text = parser.text
                            if (startAdd) {
                                for (key in mKeys.keys) {
                                    if (curTagName == key) {
                                        Log.d(TAG, key + ", " + mKeys[key] + ", " + text)
                                        data.putString(mKeys[key], text)
                                        mKeys.remove(key)
                                        break
                                    }
                                }
                                if (mKeys.isEmpty()) break
                            } else {
                                startAdd = (XML_PARSER_NAME == curTagName) && (XML_PARSER_TAG == text)
                            }
                        }
                    } else if (eventType == XmlPullParser.END_TAG) {
                        curTagName = null
                    }
                    eventType = parser.next()
                } while (eventType != XmlPullParser.END_DOCUMENT)
            } catch (e: XmlPullParserException) {
                e.printStackTrace()
                data.putString(KEY_SERVICE_TYPE, DEFAULT_DPB_KEY_SERVICE_TYPE)
                data.putString(KEY_SERVICE_CATEGORY, DEFAULT_DPB_SERVICE_CATEGORY)
            } catch (e: IOException) {
                e.printStackTrace()
                data.putString(KEY_SERVICE_TYPE, DEFAULT_DPB_KEY_SERVICE_TYPE)
                data.putString(KEY_SERVICE_CATEGORY, DEFAULT_DPB_SERVICE_CATEGORY)
            }
        } else {
            //Use the default value to send feedback
            data.putString(KEY_SERVICE_TYPE, DEFAULT_KEY_SERVICE_TYPE)
            data.putString(KEY_SERVICE_CATEGORY, DEFAULT_SERVICE_CATEGORY)
            mKeys.clear()
        }
        msg.data = data
        return mKeys.isEmpty()
    }

    @Throws(IOException::class)
    private fun getResponseResult(connection: HttpURLConnection): String {
        val reader = BufferedReader(InputStreamReader(connection.inputStream))
        val line = reader.readLine()
        Log.d(TAG, "get category list result: $line")
        reader.close()
        return line
    }

    private val mHandler: Handler = object : Handler() {
        override fun handleMessage(msg: Message) {
            super.handleMessage(msg)
            when (msg.what) {
                ID_GET_CATEGORY_LIST -> {
                    val feedbackData = getFeedbackData(msg)
                    if (feedbackData != null) {
                        sendRequest(
                            configurePostRequest(FEEDBACK_URL),
                            feedbackData,
                            ID_SEND_FEEDBACK
                        )
                    }
                }
                ID_SEND_FEEDBACK -> {
                    mProgressBar?.visibility = View.INVISIBLE
                    context?.apply { toastMsg(this.getString(R.string.framework_feedback_send_success), Toast.LENGTH_SHORT) }
                    input_message?.setText("")
                }
                ID_ERROR_HANDLING -> {
                    mProgressBar?.visibility = View.INVISIBLE
                    context?.apply { toastMsg(this.getString(R.string.framework_feedback_send_error), Toast.LENGTH_LONG) }
                }
            }
        }

        private fun getFeedbackData(msg: Message): String? {
            var jsonData: String? = null
            if (msg.data != null) {
                val srvType = msg.data.getString(KEY_SERVICE_TYPE)
                val srvCategory = msg.data.getString(KEY_SERVICE_CATEGORY)
                val appVer = context?.let { getVersion(it) }
                val platformInfo =
                    "App v" + appVer + " OS version: " + Build.VERSION.SDK_INT +
                            " device name: " + androidDeviceName
                if (region.equals("jp", ignoreCase = true)) {
                    mRegion = "日本"
                    mISOCode = "jp"
                }
                jsonData =
                    "{\"DataModel\":{\"CustName\":\"" + input_name?.text.toString() + "\"" +
                            ",\"CustEmail\":\"" + input_email?.text.toString() + "\"" +
                            ",\"Region\":\"" + mRegion + "\"" +
                            ",\"ISOCode\":\"" + mISOCode + "\"" +
                            ",\"Request\":\"" + platformInfo + "\"" +
                            ",\"SrvType\":\"" + srvType + "\"" +
                            ",\"SrvCategory\":\"" + srvCategory + "\"" +
                            ",\"ProductName \":\"" + PRODUCT_NAME + "\"" +
                            ",\"SerialNo\":\"" + input_sn?.text.toString()
                        .replace("-".toRegex(), "").uppercase() + "\"" +
                            ",\"LocalProb\":\"" + Base64.encode(
                        input_message?.text.toString().toByteArray()
                    ) + "\"" +
                            ",\"FileLog\":\"" + Base64.encode(attachment.toByteArray()) + "\"}}"
            }
            return jsonData
        }
    }

    private val attachment: String
        private get() {
            val content =
                "{\"Category\":\"" + getCategory("" + mSpinnerCategory?.selectedItemPosition) + "\"" +
                        ",\"Model\":\"" + mInputDpbModel?.text.toString() + "\"" +
                        ",\"Wifi_SSID\":\"" + getSSID().replace("\"", AppConst.EMPTY) + "\"" +
                        ",\"Wifi_BSSID\":\"" + getBSSID() + "\"" +
                        ",\"Feature\":\"" + getFeature("" + mSpinnerCategory?.selectedItemPosition + "-" + mSpinnerFeature?.selectedItemPosition) + "\"" +
                        ",\"Language\":\"" + Locale.getDefault().language + "\"" +
                        ",\"Device_SSID\":\"" + mSpinnerDevice?.selectedItem.toString() + "\"" +
                        ",\"Command_Flow\":" + "[" + getCommandFlow() + "]" + "" +
                        ",\"WOInfo\":\"" + mWo + "\"" +
                        ",\"Country\":\"" + country + "\"" +
                        ",\"FwVersion\":\"" + mInputFwVer?.text.toString() + "\"}"
            return content
        }

    private fun getCommandFlow(): String {
        return commandLogs
    }

    private fun getSSID(): String {
        if (activity != null) {
            return NetworkUtils.getWifiSSID(requireActivity())
        }
        return ""
    }

    private fun getBSSID(): String {
        if (activity != null) {
            val manager = NetworkUtils.getWifiManager(requireActivity().applicationContext)
            return manager.connectionInfo.bssid?: ""
        }
        return ""
    }

    private val androidDeviceName: String
        private get() {
            val manufacturer = Build.MANUFACTURER
            val model = Build.MODEL
            return if (model.startsWith(manufacturer)) {
                capitalize(model)
            } else {
                capitalize(manufacturer) + " " + model
            }
        }

    private fun capitalize(s: String?): String {
        if (s == null || s.isEmpty()) {
            return ""
        }
        val first = s[0]
        return if (Character.isUpperCase(first)) {
            s
        } else {
            try {
                Character.toUpperCase(first).toString() + s.substring(1)
            } catch (e: Exception) {
                s
            }
        }
    }

    private inner class MyFocusChangeListener(private val view: View) : View.OnFocusChangeListener {
        override fun onFocusChange(v: View, hasFocus: Boolean) {
            if (!hasFocus) {
                if (view.id == R.id.input_name) {
                    isValidName
                } else if (view.id == R.id.input_email) {
                    isValidEmail
                } else if (view.id == R.id.input_message) {
                    isValidMessage
                } else if (view.id == R.id.input_sn) {
                    isValidSerialNumber(true)
                }
            }
        }
    }

    private inner class MyTextWatcher (private val view: View?) : TextWatcher {
        override fun beforeTextChanged(
            s: CharSequence,
            start: Int,
            count: Int,
            after: Int
        ) {
        }

        override fun onTextChanged(
            s: CharSequence,
            start: Int,
            before: Int,
            count: Int
        ) {
        }

        override fun afterTextChanged(editable: Editable) {
            if (send == null) return
            if (isValidName && isValidEmail && isValidSerialNumber(false) && isValidMessage) enableSendBtn(
                true
            ) else enableSendBtn(false)
        }

    }

    private inner class SerialNumberWatcher(private val view: EditText?) : TextWatcher {
        override fun beforeTextChanged(
            s: CharSequence,
            start: Int,
            count: Int,
            after: Int
        ) {
        }

        override fun onTextChanged(
            s: CharSequence,
            start: Int,
            before: Int,
            count: Int
        ) {
            view?.removeTextChangedListener(this)
            if (s.length > 11) view?.setText(s.subSequence(0, 11))
            if (s.isEmpty()) view?.inputType = InputType.TYPE_CLASS_TEXT
            else view?.inputType = InputType.TYPE_CLASS_NUMBER
            if (s.length > 6) {
                if (before > 0 && s[s.length - 1] == '-') {
                    view?.setText(s.toString().replace("-".toRegex(), ""))
                }
                if (before == 0 && !s.toString().contains("-")) {
                    val sb = StringBuffer(s)
                    sb.insert(6, "-")
                    view?.setText(sb)
                }
            }
            val pos = view?.text.toString().length
            view?.setSelection(pos)
            view?.addTextChangedListener(this)
        }

        override fun afterTextChanged(editable: Editable) {
            if (send == null) return
            if (isValidName && isValidEmail && isValidSerialNumber(false) && isValidMessage) enableSendBtn(
                true
            ) else enableSendBtn(false)
        }

    }

    private fun updateFeatureContent(cateId: Int) {
        if (context != null) {
            mSpinnerFeature?.adapter = ArrayAdapter(
                requireContext(),
                R.layout.support_simple_spinner_dropdown_item,
                getFeatureItems(cateId)
            )
        }
        mSpinnerFeature?.setSelection(0)
    }

    private fun updateModelAndFwVer(pos: Int) {
        if (pos >= deviceItems.size) {
            return
        }
        val ssidKey = deviceItems[pos]
        if (!mDeviceMap.containsKey(ssidKey)) {
            return
        }
        val VALUE_COUNT = 3 // (model, fwVer, WO)
        val list = mDeviceMap[ssidKey]
        if (list?.size != VALUE_COUNT) {
            return
        }
        mInputDpbModel?.setText(list[0].replace("DPB", "DrivePro Body "))
        mInputFwVer?.setText(list[1])
        Log.d(TAG, "WO: " + list[2])
        mWo = list[2]
    }

    private fun initSpinnerDeviceMap() {
        if (context != null) {
            try {
                var deviceList = JSONObject(AppPref.getConnectedHistory(requireContext()))
                deviceList.keys().forEach { macAddr ->
                    var infoStr = deviceList[macAddr]
                    var info = JSONObject(infoStr.toString())
                    val ssidKey = info[AppConst.TAG_DPB_WIFI_SSID] as String
                    var productVal = getProductName(macAddr)
                    val fwVerVal = try {
                        if (info[AppConst.TAG_DPB_FW_VER] != null) {
                            VersionUtils.getDoubleDigitVersion(info[AppConst.TAG_DPB_FW_VER] as String)
                        } else {
                            AppConst.EMPTY
                        }
                    } catch (e: Exception) {
                        AppConst.EMPTY
                    }
                    mDeviceMap[ssidKey] = listOf(productVal, fwVerVal, "")
                }
            } catch (e: Exception) {
                mDeviceMap[AppConst.DPB] = listOf("", "", "")
            }
        } else {
            mDeviceMap[AppConst.DPB] = listOf("", "", "")
        }
    }

    private fun getProductName(key: String): String {
        var productName = key.split("/")[0]
        if (productName == Model.DPB5031 || productName == Model.DPB5032 || productName == Model.DPB5033 || productName == Model.DPB5034) {
            productName = Model.DPB30
        } else if (productName == Model.DPB5051 || productName == Model.DPB5052) {
            productName = Model.DPB60
        } else if (productName == Model.DPB5060) {
            productName = Model.DPB70
        }else if (productName == Model.DPB5070||productName == Model.DPB5071) {
            productName = Model.DPB40
        }
        return productName
    }

    private val country: String
        private get() {
            val locale: Locale = if (SDKUtils.isOverN()) {
                LocaleList.getDefault()[0]
            } else {
                Locale.getDefault()
            }
            return locale.country
        }

    private val categoryItems: Array<String>
        private get() = getStringArray(R.array.feedback_category_items)

    private fun getFeatureItems(categoryId: Int): Array<String> {
        return if (categoryId == 1) {
            getStringArray(R.array.feedback_feature_items_for_live_view)
        } else if (categoryId == 2) {
            getStringArray(R.array.feedback_feature_items_for_browse_file)
        } else if (categoryId == 3) {
            getStringArray(R.array.feedback_feature_items_for_device_settings)
        } else if (categoryId == 4) {
            getStringArray(R.array.feedback_feature_items_for_others_issues)
        } else {
            getStringArray(R.array.feedback_feature_items_for_wifi_problem)
        }
    }

    private val deviceItems: Array<String>
        private get() = mDeviceMap.keys.toTypedArray()

    private fun getStringArray(resId: Int): Array<String> {
        return context?.resources?.getStringArray(resId)?: arrayOf("")
    }

    private fun getCategory(key: String): String? {
        val relations = HashMap<String, String?>()
        relations["0"] = "Wi-Fi問題"
        relations["1"] = "即時影像"
        relations["2"] = "檔案瀏覽"
        relations["3"] = "裝置設定"
        relations["4"] = "其他問題"
        return if (!relations.containsKey(key)) {
            AppConst.EMPTY
        } else {
            relations[key]
        }
    }

    private fun getFeature(key: String): String? {
        val relations = HashMap<String, String?>()
        relations["0-0"] = "找不到Wi-Fi"
        relations["0-1"] = "無法建立連線"
        relations["0-2"] = "其他"
        relations["1-0"] = "無畫面"
        relations["1-1"] = "其他"
        relations["2-0"] = "沒有檔案"
        relations["2-1"] = "播放問題"
        relations["2-2"] = "下載問題"
        relations["2-3"] = "檔案分享"
        relations["2-4"] = "其他"
        relations["3-0"] = "設定無法保存"
        relations["3-1"] = "韌體更新"
        relations["3-2"] = "日期/時間問題"
        relations["3-3"] = "其他"
        relations["4-0"] = "記憶卡問題"
        relations["4-1"] = "檔案問題"
        relations["4-2"] = "電池問題"
        relations["4-3"] = "無法開機/關機"
        relations["4-4"] = "影像品質"
        relations["4-5"] = "其他"
        return if (!relations.containsKey(key)) {
            AppConst.EMPTY
        } else {
            relations[key]
        }
    }

    internal inner class SpinnerCategorySelectedListener :
        AdapterView.OnItemSelectedListener {
        override fun onItemSelected(
            arg0: AdapterView<*>?,
            arg1: View,
            arg2: Int,
            arg3: Long
        ) {
            updateFeatureContent(arg2)
        }

        override fun onNothingSelected(arg0: AdapterView<*>?) {}
    }

    internal inner class SpinnerDeviceSelectedListener : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(
            arg0: AdapterView<*>?,
            arg1: View,
            arg2: Int,
            arg3: Long
        ) {
            updateModelAndFwVer(arg2)
        }

        override fun onNothingSelected(arg0: AdapterView<*>?) {}
    }

    private val region: String
        private get() {
            val locale: Locale = if (SDKUtils.isOverN()) {
                LocaleList.getDefault()[0]
            } else {
                Locale.getDefault()
            }
            return locale.country
        }

    private fun updateTitle(title: String) {
        (activity as MainActivity).toolbarTitle?.text = title
    }

    companion object {
        private val TAG = FeedbackFragment::class.java.simpleName

        private const val CATEGORY_LIST_URL =
            "https://www.transcend-info.com/Service/SMSService.svc/webssl/GetSrvCategoryList"
        private const val FEEDBACK_URL =
            "https://www.transcend-info.com/Service/SMSService.svc/webssl/ServiceMailCaseAdd"

        private const val KEY_SERVICE_TYPE = "service_type"
        private const val KEY_SERVICE_CATEGORY = "service_category"
        private const val ID_ERROR_HANDLING = -1
        private const val ID_GET_CATEGORY_LIST = 0
        private const val ID_SEND_FEEDBACK = 1
        private var PRODUCT_NAME = "DrivePro Body"
        private var AppVersion = BuildConfig.VERSION_NAME
        private var XML_PARSER_TAG = "Body Camera"
        private const val XML_PARSER_NAME = "CName"
        private const val XML_PARSER_TYPE = "CType"
        private const val XML_PARSER_CATEGORY = "WebCatNo"
        const val FEEDBACK_NAME = "feedback_name"
        const val FEEDBACK_MAIL = "feedback_mail"
        const val FEEDBACK_SN = "feedback_sn"
    }

    private fun convertPixelToDp(px: Float): Float {
        val density = context?.resources?.displayMetrics?.density
        return if (density != null && density != 0f) (px * 160 / 320 * density) else px
    }

    private fun convertPtToSp(pt: Float): Float {
        return pt / 100 * 45
    }

    fun getVersion(context: Context): String? {
        var appVer = "-"
        try {
            val pkgName = context.packageName
            val manager = context.packageManager
            val pkgInfo = manager.getPackageInfo(pkgName, 0)
            appVer = pkgInfo.versionName!!
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        return appVer
    }

    private fun toastMsg(msg: String, duration: Int) {
        mainScope.launch {
            context?.apply {
                try {
                    Toast.makeText(context, msg, duration).show()
                } catch (e: Exception) {}
            }
        }
    }
}