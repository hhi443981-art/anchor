import Foundation
import AnchorCore

/// Serves the content-blocker rules Safari asks for.
/// The file is written by Anchor on this device. If it is missing, nothing is blocked.
final class ContentBlockerRequestHandler: NSObject, NSExtensionRequestHandling {
    func beginRequest(with context: NSExtensionContext) {
        let data = rulesData()
        let attachment = NSItemProvider(item: data as NSData, typeIdentifier: "public.json")
        let item = NSExtensionItem()
        item.attachments = [attachment]
        context.completeRequest(returningItems: [item], completionHandler: nil)
    }

    private func rulesData() -> Data {
        let fallback = Data("[]".utf8)
        guard let container = FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: AnchorIdentity.appGroupID
        ) else {
            return fallback
        }
        let url = container.appendingPathComponent(AnchorIdentity.blockerFileName)
        guard let data = try? Data(contentsOf: url),
              let object = try? JSONSerialization.jsonObject(with: data),
              object is [Any] else {
            return fallback
        }
        return data
    }
}
