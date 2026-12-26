//
//  DapterWidgetBundle.swift
//  DapterWidgetExtension (iOS 17+ WidgetKit)
//

import WidgetKit
import SwiftUI

@main
struct DapterWidgetBundle: WidgetBundle {
    var body: some Widget {
        SafeToSpendWidget()
        DapyMascotWidget()
    }
}
