package com.transcend.bcr.setup

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.transcend.bcr.R
import android.content.DialogInterface
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat

@Suppress("DEPRECATION")
class PermissionBottomSheetFragment : BottomSheetDialogFragment() {

    private lateinit var locationSwitch: SwitchCompat
    private lateinit var bluetoothSwitch: SwitchCompat
    private lateinit var btnContinue: Button
    val REQUEST_LOCATION = 1
    val REQUEST_BLUETOOTH = 2

    private fun requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                AlertDialog.Builder(requireContext())
                    .setMessage(requireContext().resources.getString(R.string.permission_dialog_location))
                    .setPositiveButton(requireContext().resources.getString(R.string.confirm)) { _, _ ->
                        requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_LOCATION)//NOSONAR
                    }
                    .show()
            }else{
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_LOCATION)//NOSONAR
            }
        }
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        val context = requireContext()
        val permission = Manifest.permission.BLUETOOTH_CONNECT

        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) return

        if (shouldShowRequestPermissionRationale(permission)) {
            AlertDialog.Builder(context)
                .setMessage(getString(R.string.permission_dialog_bluetooth))
                .setPositiveButton(getString(R.string.confirm)) { _, _ ->
                    requestPermissions(arrayOf(permission), REQUEST_BLUETOOTH) // NOSONAR
                }
                .show()
        } else {
            requestPermissions(arrayOf(permission), REQUEST_BLUETOOTH) // NOSONAR
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_permission_bottom_sheet, container, false)

        locationSwitch = view.findViewById(R.id.switch_location)
        bluetoothSwitch = view.findViewById(R.id.switch_bluetooth)
        btnContinue = view.findViewById(R.id.btn_continue)
        locationSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                requestLocationPermission()
            } else {
                if(isLocationPermissionGranted()){
                    buttonView.isChecked = true
                    val toast = com.transcend.bcr.view.Toast()
                    context?.apply { toast.show(this, requireContext().resources.getString(R.string.permission_disable)) }
                }
            }
        }

        bluetoothSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                requestBluetoothPermission()
            } else {
                if(isBluetoothPermissionGranted()){
                    buttonView.isChecked = true
                    val toast = com.transcend.bcr.view.Toast()
                    context?.apply { toast.show(this, requireContext().resources.getString(R.string.permission_disable))}
                }
            }
        }

        btnContinue.setOnClickListener {
            if (areAllPermissionsGranted()) {
                dismiss()
            } else {
                Toast.makeText(requireContext(), requireContext().resources.getString(R.string.permission_all), Toast.LENGTH_SHORT).show()
            }
        }
        return view
    }

    override fun onResume() {
        super.onResume()
        updateSwitchStates()
    }

    private fun updateSwitchStates() {
        locationSwitch.isChecked = isLocationPermissionGranted()
        bluetoothSwitch.isChecked = isBluetoothPermissionGranted()
        updateButtonState()
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)//NOSONAR
        when (requestCode) {
            REQUEST_LOCATION -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    locationSwitch.isChecked = true
                    updateButtonState()
                } else {
                    if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                        AlertDialog.Builder(requireContext())
                            .setMessage(requireContext().resources.getString(R.string.permission_dialog_location))
                            .setPositiveButton(requireContext().resources.getString(R.string.confirm)) { _, _ ->
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", requireContext().packageName, null)
                                }
                                startActivity(intent)
                            }
                            .show()
                    }
                    locationSwitch.isChecked = false
                }
            }
            REQUEST_BLUETOOTH -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    bluetoothSwitch.isChecked = true
                    updateButtonState()
                } else {
                    if (!shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)) {
                        AlertDialog.Builder(requireContext())
                            .setMessage(requireContext().resources.getString(R.string.permission_dialog_bluetooth))
                            .setPositiveButton(requireContext().resources.getString(R.string.confirm)) { _, _ ->
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", requireContext().packageName, null)
                                }
                                startActivity(intent)
                            }
                            .show()
                    }
                    bluetoothSwitch.isChecked = false
                }
            }
        }
    }
    private fun updateButtonState() {
        btnContinue.setBackgroundColor(
            ContextCompat.getColor(
                requireContext(),
                if (locationSwitch.isChecked && bluetoothSwitch.isChecked) R.color.transcend_red
                else R.color.multi_device_list_item_background
            )
        )
    }
    private fun isLocationPermissionGranted(): Boolean {
        val context = context ?: return false
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isBluetoothPermissionGranted(): Boolean {
        val context = context ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areAllPermissionsGranted(): Boolean {
        return isLocationPermissionGranted() && isBluetoothPermissionGranted()
    }

    private fun showPermissionToastIfNeeded() {
        if (!areAllPermissionsGranted()) {
            Toast.makeText(requireContext(), getString(R.string.permission_all), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        showPermissionToastIfNeeded()
        super.onCancel(dialog)
    }

    override fun onDismiss(dialog: DialogInterface) {
        showPermissionToastIfNeeded()
        super.onDismiss(dialog)
    }
}