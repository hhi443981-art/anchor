// swift-tools-version:5.9
import PackageDescription

let package = Package(
    name: "AnchorCore",
    platforms: [
        .iOS(.v16),
        .macOS(.v12),
    ],
    products: [
        .library(name: "AnchorCore", targets: ["AnchorCore"]),
    ],
    targets: [
        .target(name: "AnchorCore", path: "Sources/AnchorCore"),
        .testTarget(
            name: "AnchorCoreTests",
            dependencies: ["AnchorCore"],
            path: "Tests/AnchorCoreTests"
        ),
    ]
)
