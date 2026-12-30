// Draws the iOS app icon: swift tools/make_ios_icon.swift
import AppKit

let size = 1024
let context = CGContext(
    data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
    space: CGColorSpace(name: CGColorSpace.sRGB)!,
    bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue // App icons can't have transparency.
)!

func color(_ hex: Int) -> CGColor {
    CGColor(srgbRed: CGFloat(hex >> 16 & 255) / 255, green: CGFloat(hex >> 8 & 255) / 255, blue: CGFloat(hex & 255) / 255, alpha: 1)
}

func circle(_ x: CGFloat, _ y: CGFloat, _ radius: CGFloat, _ hex: Int) {
    context.setFillColor(color(hex))
    context.fillEllipse(in: CGRect(x: x - radius, y: y - radius, width: radius * 2, height: radius * 2))
}

let background = CGGradient(colorsSpace: nil, colors: [color(0xE0304A), color(0xB01830)] as CFArray, locations: nil)!
context.drawLinearGradient(background, start: CGPoint(x: 0, y: 1024), end: CGPoint(x: 1024, y: 0), options: [])
circle(512, 512, 330, 0xFFFFFF)
circle(512, 512, 266, 0x1C6FD1)
circle(512, 512, 208, 0x4FA8F5)
circle(418, 606, 72, 0xE3F3FF)

let image = NSBitmapImageRep(cgImage: context.makeImage()!)
let output = URL(fileURLWithPath: "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png")
try! image.representation(using: .png, properties: [:])!.write(to: output)
