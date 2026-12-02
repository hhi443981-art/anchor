import Foundation
import SafariServices
import AnchorCore

/// Writes the Safari content-blocker list on this device and asks Safari to reload it.
/// The JSON is produced from the local site list. Nothing is uploaded.
enum BlockerSync {
    @discardableResult
    static func publish(protectionEnabled: Bool, sites: [String]) -> Bool {
        let json = contentBlockerJSON(protectionOn: protectionEnabled, sites: sites)
        guard let container = FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: AnchorIdentity.appGroupID
        ) else {
            return false
        }
        var directory = container
        var directoryValues = URLResourceValues()
        directoryValues.isExcludedFromBackup = true
        try? directory.setResourceValues(directoryValues)
        let url = container.appendingPathComponent(AnchorIdentity.blockerFileName)
        do {
            try json.write(to: url, atomically: true, encoding: .utf8)
            var file = url
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try file.setResourceValues(values)
        } catch {
            return false
        }
        SFContentBlockerManager.reloadContentBlocker(withIdentifier: AnchorIdentity.contentBlockerID) { _ in }
        return true
    }

    static func refreshEnabled(completion: @escaping (Bool) -> Void) {
        SFContentBlockerManager.getStateOfContentBlocker(
            withIdentifier: AnchorIdentity.contentBlockerID
        ) { state, _ in
            let enabled = state?.isEnabled ?? false
            DispatchQueue.main.async {
                completion(enabled)
            }
        }
    }
}
