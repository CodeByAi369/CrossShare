//
//  UIImage+.swift
//  CrossShare_iOS
//
//  Created by ts on 2025/5/7.
//

import Foundation
import UIKit
import AVKit
import AVFoundation
import ImageIO
import UniformTypeIdentifiers

extension UIImage {

    var cmSampleBuffer: CMSampleBuffer? {
        guard let jpegData = jpegData(compressionQuality: 1) else { return nil }
        return sampleBufferFromJPEGData(jpegData)
    }

    private func sampleBufferFromJPEGData(_ jpegData: Data) -> CMSampleBuffer? {

        guard let cgImage = cgImage else { return nil }
        let rawPixelSize = CGSize(width: cgImage.width, height: cgImage.height)

        var format: CMFormatDescription? = nil
        let _ = CMVideoFormatDescriptionCreate(
            allocator: kCFAllocatorDefault,
            codecType: kCMVideoCodecType_JPEG,
            width: Int32(rawPixelSize.width),
            height: Int32(rawPixelSize.height),
            extensions: nil,
            formatDescriptionOut: &format)

        do {
            let cmBlockBuffer = try jpegData.toCMBlockBuffer()
            var size = jpegData.count
            var sampleBuffer: CMSampleBuffer? = nil
            let nowTime = CMTime(seconds: CACurrentMediaTime(), preferredTimescale: 60)
            let _1_60_s = CMTime(value: 1, timescale: 60)

            var timingInfo: CMSampleTimingInfo = CMSampleTimingInfo(
                duration: _1_60_s,
                presentationTimeStamp: nowTime,
                decodeTimeStamp: .invalid)

            let _ = CMSampleBufferCreateReady(
                allocator: kCFAllocatorDefault,
                dataBuffer: cmBlockBuffer,
                formatDescription: format,
                sampleCount: 1,
                sampleTimingEntryCount: 1,
                sampleTimingArray: &timingInfo,
                sampleSizeEntryCount: 1,
                sampleSizeArray: &size,
                sampleBufferOut: &sampleBuffer)

            if sampleBuffer != nil {
                return sampleBuffer

            } else {
                Logger.info("sampleBuffer is nil")
                return nil
            }
        } catch {
            Logger.info("error ugh \(error.localizedDescription)")
            return nil
        }
    }

    func pixelBuffer() -> CVPixelBuffer? {
        let width = Int(size.width)
        let height = Int(size.height)

        let attributes: [String: Any] = [
            kCVPixelBufferCGImageCompatibilityKey as String: true,
            kCVPixelBufferCGBitmapContextCompatibilityKey as String: true
        ]

        var pixelBuffer: CVPixelBuffer?
        let status = CVPixelBufferCreate(
            kCFAllocatorDefault,
            width,
            height,
            kCVPixelFormatType_32ARGB,
            attributes as CFDictionary,
            &pixelBuffer
        )

        guard status == kCVReturnSuccess, let buffer = pixelBuffer else {
            return nil
        }

        CVPixelBufferLockBaseAddress(buffer, CVPixelBufferLockFlags(rawValue: 0))
        defer { CVPixelBufferUnlockBaseAddress(buffer, CVPixelBufferLockFlags(rawValue: 0)) }

        let context = CGContext(
            data: CVPixelBufferGetBaseAddress(buffer),
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: CVPixelBufferGetBytesPerRow(buffer),
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.noneSkipFirst.rawValue
        )

        guard let cgContext = context, let cgImage = self.cgImage else {
            return nil
        }

        cgContext.draw(cgImage, in: CGRect(x: 0, y: 0, width: width, height: height))

        return buffer
    }
    
    /// Compress image to thumbnail for PIP display
    /// - Parameters:
    ///   - maxSize: Maximum dimension (width or height), default 200 pixels
    ///   - quality: JPEG compression quality (0.0-1.0), default 0.8
    ///   - stripMetadata: Remove EXIF/metadata to reduce file size, default true
    /// - Returns: Compressed image
    func compressedThumbnail(maxSize: CGFloat = 200, quality: CGFloat = 0.8, stripMetadata: Bool = true) -> UIImage? {
        let originalSize = self.size
        let maxDimension = max(originalSize.width, originalSize.height)
        
        var targetImage = self
        
        // Step 1: Resize proportionally if image is too large
        if maxDimension > maxSize {
            let scale = maxSize / maxDimension
            let newSize = CGSize(width: originalSize.width * scale, height: originalSize.height * scale)
            
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1.0
            format.prefersExtendedRange = false
            format.opaque = true

            // Use UIGraphicsImageRenderer for high-quality resize
            let renderer = UIGraphicsImageRenderer(size: newSize, format: format)
            targetImage = renderer.image { _ in
                UIColor.white.setFill()
                UIBezierPath(rect: CGRect(origin: .zero, size: newSize)).fill()
                self.draw(in: CGRect(origin: .zero, size: newSize))
            }
        }
        
        // Step 2: Compress to JPEG Data (with optional metadata removal)
        guard let cgImage = targetImage.cgImage else { return targetImage }
        
        let jpegData: Data?
        if stripMetadata {
            // Use CGImageDestination to create JPEG without metadata
            let mutableData = NSMutableData()
            guard let destination = CGImageDestinationCreateWithData(mutableData as CFMutableData, UTType.jpeg.identifier as CFString, 1, nil) else {
                return targetImage
            }
            
            // Configure compression settings without metadata
            let options: [CFString: Any] = [
                kCGImageDestinationLossyCompressionQuality: quality,
                kCGImageDestinationMetadata: [:] as CFDictionary // Empty metadata
            ]
            
            CGImageDestinationAddImage(destination, cgImage, options as CFDictionary)
            CGImageDestinationFinalize(destination)
            jpegData = mutableData as Data
        } else {
            // Standard JPEG compression with metadata preserved
            jpegData = targetImage.jpegData(compressionQuality: quality)
        }
        
        // Step 3: Rebuild UIImage from compressed JPEG data
        guard let compressedData = jpegData,
              let compressedImage = UIImage(data: compressedData) else {
            return targetImage
        }
        
        // Log compression info
        let dataSizeKB = Double(compressedData.count) / 1024.0
        Logger.info("[Image Compression] Original: \(originalSize.width)x\(originalSize.height), Compressed: \(compressedImage.size.width)x\(compressedImage.size.height), Data size: \(String(format: "%.2f", dataSizeKB)) KB, Quality: \(quality), Metadata stripped: \(stripMetadata)")
        
        return compressedImage
    }
}

