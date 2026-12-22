import Foundation

@objc public class AndroidRestoreCredentials: NSObject {
    public let pluginVersion = "9.0.0"

    @objc public func unsupportedResult() -> [String: Any] {
        return [
            "supported": false,
            "largeBlobSupported": false,
            "platform": "ios",
            "reason": "Android Restore Credentials is only supported on Android."
        ]
    }

    @objc public func getPluginVersion() -> String {
        return pluginVersion
    }
}
