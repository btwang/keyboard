import UIKit
import SharedUI

/// 方向锁定：根据共享层 OrientationGate 的标志限制当前支持的界面方向。
class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        let landscape = OrientationGate.shared.wantsLandscape
        print("KeyboardAppDelegate supportedOrientations landscape=\(landscape)")
        return landscape ? .landscape : .portrait
    }
}
