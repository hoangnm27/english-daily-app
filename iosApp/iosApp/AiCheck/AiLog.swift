#if AI_CHECK
import Foundation
import os
import UIKit
import Darwin

/// Log sink, memory numbers and device facts for the hidden AI check screen (plan v3.23.0, Phase 0).
/// Every line goes to the console (prefix AICHECK), to Documents/ai-check.log and to the on-screen log.
enum AiLog {
    static var sink: ((String) -> Void)?
    static var memoryWarnings = 0
    private static var started = false
    private static let lock = NSLock()

    static var docs: URL { FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0] }
    static var logURL: URL { docs.appendingPathComponent("ai-check.log") }

    /// A fixed string that only a build with the AI check screen contains. ios.yml looks for it in the binary: a main, tag or
    /// release build that carries it fails, a feat/ios-** build must carry it (plan v3.23.0, F2).
    static let marker = "AICHECK ---- build with the AI check screen"

    static func start() {
        if started { return }
        started = true
        print(marker)
        NotificationCenter.default.addObserver(forName: UIApplication.didReceiveMemoryWarningNotification, object: nil, queue: .main) { _ in
            memoryWarnings += 1
            say("MEMORY WARNING #\(memoryWarnings) " + mem())
        }
    }

    static func say(_ s: String) {
        let line = "AICHECK " + s
        print(line)
        let stamped = ISO8601DateFormatter().string(from: Date()) + " " + line + "\n"
        lock.lock()
        if let data = stamped.data(using: .utf8) {
            if let h = try? FileHandle(forWritingTo: logURL) {
                _ = try? h.seekToEnd()
                try? h.write(contentsOf: data)
                try? h.close()
            } else {
                try? data.write(to: logURL)
            }
        }
        lock.unlock()
        DispatchQueue.main.async { sink?(line) }
    }

    static func availMB() -> Int { Int(os_proc_available_memory()) / 1_048_576 }

    static func footprintMB() -> Int {
        var info = task_vm_info_data_t()
        var count = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
        let kr = withUnsafeMutablePointer(to: &info) { p in
            p.withMemoryRebound(to: integer_t.self, capacity: Int(count)) { task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &count) }
        }
        return kr == KERN_SUCCESS ? Int(info.phys_footprint) / 1_048_576 : -1
    }

    static func thermal() -> String {
        switch ProcessInfo.processInfo.thermalState {
        case .nominal: return "nominal"
        case .fair: return "fair"
        case .serious: return "serious"
        case .critical: return "critical"
        @unknown default: return "unknown"
        }
    }

    /// A tutor call line ("tutor kind=... ms=... err=...") with the memory still available and the thermal state at its end,
    /// so memory (bar C5) is measured per call. Any other line is returned unchanged. AI check builds only (the log is set only there).
    static func withMemory(_ line: String) -> String {
        (line.hasPrefix("tutor kind=") || line.hasPrefix("tutor turn ")) ? line + " avail=\(availMB())MB thermal=\(thermal())" : line
    }

    /// One short line: available memory (os_proc_available_memory), footprint, thermal state, memory warnings so far.
    static func mem() -> String { "avail=\(availMB())MB foot=\(footprintMB())MB thermal=\(thermal()) warn=\(memoryWarnings)" }

    static func deviceModel() -> String {
        var u = utsname()
        uname(&u)
        return withUnsafePointer(to: &u.machine) { $0.withMemoryRebound(to: CChar.self, capacity: 1) { String(cString: $0) } }
    }

    static func osText() -> String { "\(UIDevice.current.systemName) \(UIDevice.current.systemVersion)" }

    static func freeDiskMB() -> Int {
        let v = try? docs.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey])
        return Int((v?.volumeAvailableCapacityForImportantUsage ?? 0) / 1_048_576)
    }

    static func header() {
        let info = Bundle.main.infoDictionary
        let ver = (info?["CFBundleShortVersionString"] as? String ?? "?") + " (" + (info?["CFBundleVersion"] as? String ?? "?") + ")"
        var flags = "AI_CHECK"
        #if AI_CHECK_ORT
        flags += " AI_CHECK_ORT"
        #endif
        say("---- AI check ---- app=\(ver) flags=[\(flags)]")
        say("device=\(deviceModel()) os=\(UIDevice.current.systemName) \(UIDevice.current.systemVersion) locale=\(Locale.current.identifier) languages=\(Locale.preferredLanguages.joined(separator: ","))")
        say("freeDisk=\(freeDiskMB())MB lowPower=\(ProcessInfo.processInfo.isLowPowerModeEnabled) RAM=\(ProcessInfo.processInfo.physicalMemory / 1_048_576)MB " + mem())
    }

    static func median(_ v: [Double]) -> Double {
        let s = v.sorted()
        if s.isEmpty { return 0 }
        return s.count % 2 == 1 ? s[s.count / 2] : (s[s.count / 2 - 1] + s[s.count / 2]) / 2
    }

    static func f2(_ d: Double) -> String { String(format: "%.2f", d) }
}
#endif
