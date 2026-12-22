import Foundation
import Capacitor

@objc(AndroidRestoreCredentialsPlugin)
public class AndroidRestoreCredentialsPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "AndroidRestoreCredentialsPlugin"
    public let jsName = "AndroidRestoreCredentials"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "isSupported", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "createRestoreCredential", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "createLocalRestoreCredential", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getRestoreCredential", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "writeLargeBlob", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "readLargeBlob", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "clearRestoreCredential", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSyncMarker", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setSyncMarker", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getPluginVersion", returnType: CAPPluginReturnPromise)
    ]

    private let implementation = AndroidRestoreCredentials()
    private let unsupportedMessage = "Android Restore Credentials is only supported on Android."
    private let unsupportedCode = "UNSUPPORTED"

    @objc func isSupported(_ call: CAPPluginCall) {
        call.resolve(implementation.unsupportedResult())
    }

    @objc func createRestoreCredential(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func createLocalRestoreCredential(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func getRestoreCredential(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func writeLargeBlob(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func readLargeBlob(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func clearRestoreCredential(_ call: CAPPluginCall) {
        call.reject(unsupportedMessage, unsupportedCode)
    }

    @objc func getSyncMarker(_ call: CAPPluginCall) {
        call.resolve([
            "synced": false,
            "pendingClear": false
        ])
    }

    @objc func setSyncMarker(_ call: CAPPluginCall) {
        call.resolve()
    }

    @objc func getPluginVersion(_ call: CAPPluginCall) {
        call.resolve([
            "version": implementation.getPluginVersion()
        ])
    }
}
