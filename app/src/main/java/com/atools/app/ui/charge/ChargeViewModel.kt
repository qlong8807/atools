package com.atools.app.ui.charge

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atools.app.data.ChargeDatabase
import com.atools.app.data.ChargeDevice
import com.atools.app.data.ChargeRecord
import com.atools.app.data.DevicePhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DeviceSort {
    MOST_RECENT,
    LEAST_RECENT,
}

class ChargeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ChargeDatabase.get(application)
    private val photos = DevicePhotoStore(application)

    private val _devices = MutableStateFlow<List<ChargeDevice>>(emptyList())
    val devices: StateFlow<List<ChargeDevice>> = _devices.asStateFlow()

    private val _sort = MutableStateFlow(DeviceSort.MOST_RECENT)
    val sort: StateFlow<DeviceSort> = _sort.asStateFlow()

    private val _history = MutableStateFlow<List<ChargeRecord>>(emptyList())
    val history: StateFlow<List<ChargeRecord>> = _history.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _devices.value = db.listDevices()
        }
    }

    fun toggleSort() {
        _sort.update { if (it == DeviceSort.MOST_RECENT) DeviceSort.LEAST_RECENT else DeviceSort.MOST_RECENT }
    }

    fun addDevice(name: String, photoPath: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            db.addDevice(name.trim(), photoPath, System.currentTimeMillis())
            _devices.value = db.listDevices()
            _message.value = "已添加设备"
        }
    }

    fun updateDevice(id: Long, name: String, photoPath: String?, oldPhotoPath: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            db.updateDevice(id, name.trim(), photoPath)
            if (oldPhotoPath != null && oldPhotoPath != photoPath) photos.delete(oldPhotoPath)
            _devices.value = db.listDevices()
            _message.value = "已保存修改"
        }
    }

    fun deleteDevice(deviceId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val device = db.getDevice(deviceId)
            db.deleteDevice(deviceId)
            photos.delete(device?.photoPath)
            _devices.value = db.listDevices()
            _message.value = "已删除设备"
        }
    }

    fun charge(deviceId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.addCharge(deviceId, System.currentTimeMillis())
            _devices.value = db.listDevices()
            _history.value = db.listCharges(deviceId)
            _message.value = "已记录充电"
        }
    }

    fun loadHistory(deviceId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            _history.value = db.listCharges(deviceId)
        }
    }

    suspend fun getDevice(deviceId: Long): ChargeDevice? = withContext(Dispatchers.IO) {
        db.getDevice(deviceId)
    }

    fun photoStore(): DevicePhotoStore = photos

    fun messageShown() {
        _message.value = null
    }
}
