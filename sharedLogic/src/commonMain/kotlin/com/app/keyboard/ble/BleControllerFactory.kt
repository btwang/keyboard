package com.app.keyboard.ble

/**
 * 对外暴露的统一入口，简化 Android / iOS 创建控制器的方式。
 */
object BleControllerFactory {

    /**
     * 创建设备选择页控制器。
     *
     * @param platformContext Android 传 Application/Activity Context；iOS 传 null。
     */
    fun createDeviceSelectionController(platformContext: Any? = null): BleDeviceSelectionController {
        val repository = createBleRepository(platformContext)
        return BleDeviceSelectionController(repository)
    }
}
