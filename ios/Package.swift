// swift-tools-version: 5.9
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

let package = Package(
    name: "Dapter",
    defaultLocalization: "en",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(
            name: "Dapter",
            targets: ["Dapter"]),
    ],
    dependencies: [],
    targets: [
        .target(
            name: "Dapter",
            path: "Dapter",
            exclude: [
                "App/DapterApp.swift",
                "Info.plist",
                "Dapter.entitlements"
            ],
            resources: []
        ),
        .testTarget(
            name: "DapterTests",
            dependencies: ["Dapter"],
            path: "DapterTests"
        ),
    ]
)
