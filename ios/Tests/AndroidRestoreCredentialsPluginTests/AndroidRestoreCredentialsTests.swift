import XCTest
@testable import AndroidRestoreCredentialsPlugin

class AndroidRestoreCredentialsTests: XCTestCase {
    func testPluginVersionAndUnsupportedResult() {
        let implementation = AndroidRestoreCredentials()
        XCTAssertEqual(implementation.getPluginVersion(), "8.0.0")

        let status = implementation.unsupportedResult()
        XCTAssertEqual(status["supported"] as? Bool, false)
        XCTAssertEqual(status["largeBlobSupported"] as? Bool, false)
        XCTAssertEqual(status["platform"] as? String, "ios")
        XCTAssertNotNil(status["reason"] as? String)
    }
}
