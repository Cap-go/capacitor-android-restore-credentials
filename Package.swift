// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "CapgoCapacitorAndroidRestoreCredentials",
    platforms: [.iOS(.v16)],
    products: [
        .library(
            name: "CapgoCapacitorAndroidRestoreCredentials",
            targets: ["AndroidRestoreCredentialsPlugin"])
    ],
    dependencies: [
        .package(url: "https://github.com/ionic-team/capacitor.git", from: "9.0.0")
    ],
    targets: [
        .target(
            name: "AndroidRestoreCredentialsPlugin",
            dependencies: [
                .product(name: "Capacitor", package: "capacitor")
            ],
            path: "ios/Sources/AndroidRestoreCredentialsPlugin"),
        .testTarget(
            name: "AndroidRestoreCredentialsPluginTests",
            dependencies: ["AndroidRestoreCredentialsPlugin"],
            path: "ios/Tests/AndroidRestoreCredentialsPluginTests")
    ]
)
