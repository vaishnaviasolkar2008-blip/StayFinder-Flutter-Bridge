import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() {
  runApp(const StayFinderBridgeApp());
}

class StayFinderBridgeApp extends StatelessWidget {
  const StayFinderBridgeApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'StayFinder Khamgaon',
      theme: ThemeData.dark(useMaterial3: true),
      home: const CameraBridgeHomePage(),
    );
  }
}

class CameraBridgeHomePage extends StatefulWidget {
  const CameraBridgeHomePage({super.key});

  @override
  State<CameraBridgeHomePage> createState() => _CameraBridgeHomePageState();
}

class _CameraBridgeHomePageState extends State<CameraBridgeHomePage> {
  static const MethodChannel _cameraChannel =
      MethodChannel('com.stayfinder.khamgaon/camera');

  String? _photoPath;
  String? _errorText;
  bool _isOpening = false;

  Future<void> _openNativeCamera() async {
    if (_isOpening) return;
    setState(() {
      _isOpening = true;
      _errorText = null;
    });

    try {
      final String? resultPath =
          await _cameraChannel.invokeMethod<String>('openCamera');
      if (!mounted) return;
      setState(() {
        _photoPath = resultPath;
        _errorText = (resultPath == null || resultPath.isEmpty)
            ? 'Camera returned empty path.'
            : null;
      });
    } on PlatformException catch (e) {
      if (!mounted) return;
      final msg =
          'PlatformException [${e.code}]: ${e.message ?? "No message"}';
      setState(() => _errorText = msg);
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
    } catch (e) {
      if (!mounted) return;
      final msg = 'Error: $e';
      setState(() => _errorText = msg);
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
    } finally {
      if (mounted) {
        setState(() => _isOpening = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final hasPhoto = _photoPath != null && File(_photoPath!).existsSync();

    return Scaffold(
      appBar: AppBar(title: const Text('StayFinder Khamgaon')),
      body: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Container(
              width: double.infinity,
              height: 300,
              decoration: BoxDecoration(
                color: Colors.black26,
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: Colors.white24),
              ),
              clipBehavior: Clip.antiAlias,
              child: hasPhoto
                  ? Image.file(File(_photoPath!), fit: BoxFit.cover)
                  : const Center(child: Text('No Live Photo')),
            ),
            const SizedBox(height: 16),
            const Text('Open Camera दाबून फोटो घ्या.'),
            if (_photoPath != null) ...[
              const SizedBox(height: 8),
              Text(
                'Photo saved: $_photoPath',
                textAlign: TextAlign.center,
                style: const TextStyle(fontSize: 12, color: Colors.white70),
              ),
            ],
            if (_errorText != null) ...[
              const SizedBox(height: 12),
              Container(
                width: double.infinity,
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(
                  color: Colors.red.withOpacity(0.18),
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: Colors.redAccent),
                ),
                child: Text(
                  _errorText!,
                  style: const TextStyle(color: Colors.redAccent, fontSize: 13),
                ),
              ),
            ],
            const SizedBox(height: 20),
            FilledButton.icon(
              onPressed: _isOpening ? null : _openNativeCamera,
              icon: const Icon(Icons.camera_alt),
              label: Text(_isOpening ? 'Opening...' : 'Open Camera'),
            ),
          ],
        ),
      ),
    );
  }
}
