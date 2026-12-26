"""Keep SherpaOnnxC framework metadata consistent with its built Mach-O."""
import plistlib
import re
import subprocess

IOS_DEPLOYMENT_TARGET = "15.0"


def verify_sherpa_framework(vendor, variant, *, repair=False):
    framework = vendor / "ios-shared/sherpa-onnx.xcframework" / variant / "SherpaOnnxC.framework"
    binary = framework / "SherpaOnnxC"
    metadata = framework / "Info.plist"
    output = subprocess.check_output(["xcrun", "vtool", "-show-build", str(binary)], text=True)
    versions = re.findall(r"^\s*minos\s+(\S+)\s*$", output, re.M)
    platform = "IOSSIMULATOR" if variant.endswith("simulator") else "IOS"
    platforms = re.findall(r"^\s*platform\s+(\S+)\s*$", output, re.M)
    if not versions or len(platforms) != len(versions) or any(
        value != IOS_DEPLOYMENT_TARGET for value in versions
    ) or any(value != platform for value in platforms):
        raise ValueError(f"{binary}: expected {platform} minimum {IOS_DEPLOYMENT_TARGET}, got platforms={platforms}, versions={versions}; rebuild SherpaOnnxC")
    info = plistlib.loads(metadata.read_bytes())
    if info.get("MinimumOSVersion") != IOS_DEPLOYMENT_TARGET:
        if not repair:
            raise ValueError(f"{metadata}: MinimumOSVersion must match Mach-O {IOS_DEPLOYMENT_TARGET}")
        info["MinimumOSVersion"] = IOS_DEPLOYMENT_TARGET
        metadata.write_bytes(plistlib.dumps(info, sort_keys=False))
