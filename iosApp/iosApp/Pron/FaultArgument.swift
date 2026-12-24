#if AI_CHECK
import Foundation

/// The `-BIKID_FAULT <mode>` launch argument of the model-download device checks. Only AI_CHECK builds read it.
enum FaultArgument {
    static let modes = ["net-drop", "disk-full", "truncate"]

    static func current() -> String? {
        let args = ProcessInfo.processInfo.arguments
        guard let i = args.firstIndex(of: "-BIKID_FAULT"), i + 1 < args.count else { return nil }
        let mode = args[i + 1]
        return modes.contains(mode) ? mode : nil
    }
}
#endif
