import ComposeApp
import UIKit

/// Nuvio Z: shake to report a problem. The window is the last to hear of a shake, so this works on every
/// screen, and the player needs to know nothing about it.
extension UIWindow {
    open override func motionEnded(_ motion: UIEvent.EventSubtype, with event: UIEvent?) {
        if motion == .motionShake { ReportIosKt.phoneShaken() }
        super.motionEnded(motion, with: event)
    }
}
