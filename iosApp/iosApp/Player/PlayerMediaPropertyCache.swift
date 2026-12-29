import Foundation

/// Kotlin's synchronous media-info getter reads this snapshot; all mpv reads stay on its serial executor.
final class PlayerMediaPropertyCache {
    private let lock = NSLock()
    private var values: [String: String] = [:]
    private var lastRead: TimeInterval = -.infinity
    private static let names = [
        "current-tracks/video/codec", "video-params/w", "video-params/h", "container-fps",
        "video-bitrate", "current-tracks/audio/codec", "audio-params/channel-count", "audio-params/samplerate",
        // Read by PlayerPictureCheck.kt: whether mpv dropped the picture by itself.
        "vid", "options/vid", "track-list",
        // Read by PlayerMediaInfo.kt: Dolby Vision, HDR and bit depth.
        "current-tracks/video/dolby-vision-profile", "video-params/gamma", "video-params/pixelformat"
    ]

    func value(for name: String) -> String {
        lock.lock()
        defer { lock.unlock() }
        return values[name] ?? ""
    }

    /// Called only by the mpv executor. Native work happens outside the cache lock.
    func refresh(now: TimeInterval, force: Bool = false, read: (String) -> String) {
        guard force || now - lastRead >= 1 else { return }
        var next = Dictionary(uniqueKeysWithValues: Self.names.map { ($0, read($0)) })
        next.merge(chapters(read: read)) { _, chapter in chapter }
        lock.lock()
        values = next
        lock.unlock()
        lastRead = now
    }

    /// Read by PlayerChapters.kt. A file's chapters never change, so they are read once per file.
    private func chapters(read: (String) -> String) -> [String: String] {
        let countName = "chapter-list/count"
        let count = read(countName)
        lock.lock()
        let known = values
        lock.unlock()
        if known[countName] == count {
            return known.filter { $0.key.hasPrefix("chapter-list/") }
        }
        var found = [countName: count]
        for index in 0..<min(max(Int(count) ?? 0, 0), 200) {
            for field in ["time", "title"] {
                let name = "chapter-list/\(index)/\(field)"
                found[name] = read(name)
            }
        }
        return found
    }

    /// Called on the same serial executor when switching files.
    func clear() {
        lock.lock()
        values.removeAll()
        lock.unlock()
        lastRead = -.infinity
    }
}
