// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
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
