// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
import SwiftUI
import SharedUI

/// 承载 Compose Multiplatform 共享界面（HomeScreen，含 1:1 Keyboard/Touchpad/Media/Gamepad）
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        guard let vc = MainViewController_iosKt.getMainViewController() as? UIViewController else {
            fatalError("getMainViewController() 未返回 UIViewController")
        }
        return vc
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
