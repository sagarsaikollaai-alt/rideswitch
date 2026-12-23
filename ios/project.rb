# Makes RideSwitch.xcodeproj again after files are added: gem install xcodeproj && ruby ios/project.rb
require "xcodeproj"
Dir.chdir(__dir__)
FileUtils.rm_rf("RideSwitch.xcodeproj")
project = Xcodeproj::Project.new("RideSwitch.xcodeproj")
app = project.new_target(:application, "RideSwitch", :ios, "16.0", nil, :swift)
tests = project.new_target(:ui_test_bundle, "UITests", :ios, "16.0", nil, :swift)
tests.add_dependency(app)
group = project.main_group.new_group("RideSwitch", "RideSwitch")
app.add_file_references(Dir["RideSwitch/*.swift"].sort.map { |f| group.new_file(File.basename(f)) })
app.add_resources([group.new_file("Assets.xcassets")] + Dir["RideSwitch/Fonts/*"].sort.map { |f| group.new_file("Fonts/" + File.basename(f)) })
tests.add_file_references(Dir["UITests/*.swift"].sort.map { |f| project.main_group.find_subpath("UITests", true).tap { |g| g.path = "UITests" }.new_file(File.basename(f)) })
common = { "SWIFT_VERSION" => "5.0", "GENERATE_INFOPLIST_FILE" => "YES", "CODE_SIGN_STYLE" => "Automatic", "TARGETED_DEVICE_FAMILY" => "1", "MARKETING_VERSION" => "0.2", "CURRENT_PROJECT_VERSION" => "2" }
app.build_configurations.each do |c|
  c.build_settings.merge!(common, {
    "PRODUCT_BUNDLE_IDENTIFIER" => "app.rideswitch.trial", "PRODUCT_NAME" => "RideSwitch", "ASSETCATALOG_COMPILER_APPICON_NAME" => "AppIcon",
    "INFOPLIST_KEY_CFBundleDisplayName" => "RideSwitch", "INFOPLIST_KEY_UILaunchScreen_Generation" => "YES", "INFOPLIST_KEY_UIApplicationSceneManifest_Generation" => "YES",
    "INFOPLIST_KEY_UISupportedInterfaceOrientations" => "UIInterfaceOrientationPortrait", "INFOPLIST_KEY_ITSAppUsesNonExemptEncryption" => "NO",
    "INFOPLIST_KEY_NSLocationWhenInUseUsageDescription" => "Used to fill in your pickup place when you leave it empty, and by Uber's and Ola's pages if you ask them to find you."
  })
  c.build_settings.delete("ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME")
end
tests.build_configurations.each { |c| c.build_settings.merge!(common, { "PRODUCT_BUNDLE_IDENTIFIER" => "app.rideswitch.trial.uitests", "TEST_TARGET_NAME" => "RideSwitch" }) }
scheme = Xcodeproj::XCScheme.new
scheme.add_build_target(app); scheme.add_test_target(tests); scheme.set_launch_target(app)
project.save
scheme.save_as("RideSwitch.xcodeproj", "RideSwitch", true)
