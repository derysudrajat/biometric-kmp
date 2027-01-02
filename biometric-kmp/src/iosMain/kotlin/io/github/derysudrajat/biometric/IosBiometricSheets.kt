package io.github.derysudrajat.biometric

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIAction
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleActionSheet
import platform.UIKit.UIApplication
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIDevice
import platform.UIKit.UIFont
import platform.UIKit.UIFontTextStyleBody
import platform.UIKit.UIFontTextStyleFootnote
import platform.UIKit.UIFontTextStyleHeadline
import platform.UIKit.UIFontTextStyleSubheadline
import platform.UIKit.UIFontTextStyleTitle3
import platform.UIKit.UIImage
import platform.UIKit.UIImageView
import platform.UIKit.UILabel
import platform.UIKit.UILayoutConstraintAxisHorizontal
import platform.UIKit.UILayoutConstraintAxisVertical
import platform.UIKit.UILayoutPriorityFittingSizeLevel
import platform.UIKit.UILayoutPriorityRequired
import platform.UIKit.UIModalPresentationPageSheet
import platform.UIKit.UIPresentationController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIScreen
import platform.UIKit.UIScrollView
import platform.UIKit.UISheetPresentationControllerDetent
import platform.UIKit.UIStackView
import platform.UIKit.UIStackViewAlignmentCenter
import platform.UIKit.UIStackViewAlignmentFill
import platform.UIKit.UIStackViewAlignmentTop
import platform.UIKit.UIView
import platform.UIKit.UIViewContentMode
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.accessibilityLabel
import platform.UIKit.labelColor
import platform.UIKit.popoverPresentationController
import platform.UIKit.presentationController
import platform.UIKit.secondaryLabelColor
import platform.UIKit.secondarySystemBackgroundColor
import platform.UIKit.separatorColor
import platform.UIKit.sheetPresentationController
import platform.UIKit.systemBackgroundColor
import platform.UIKit.tertiaryLabelColor

private fun iosMajorVersion(): Int =
    UIDevice.currentDevice.systemVersion.substringBefore('.').toIntOrNull() ?: 0

internal fun findTopViewController(): UIViewController? {
    val scenes = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
    val activeScene = scenes.firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?: scenes.firstOrNull()
    val windows = activeScene?.windows?.filterIsInstance<UIWindow>().orEmpty()
    val root = windows.firstOrNull { it.isKeyWindow() }?.rootViewController
        ?: windows.firstOrNull { !it.hidden }?.rootViewController
        ?: return null
    var top: UIViewController = root
    while (true) {
        val next = top.presentedViewController
        if (next == null || next.isBeingDismissed()) return top
        top = next
    }
}

/** Option 1: native iOS action sheet listing all custom fallbacks (plus passcode if allowed). */
@OptIn(ExperimentalForeignApi::class)
internal fun presentIosFallbackActionSheet(
    request: BiometricRequest,
    onSelectFallback: (BiometricFallback) -> Unit,
    onUsePasscode: () -> Unit,
    onCancel: () -> Unit,
): Boolean {
    val presenter = findTopViewController() ?: return false
    val alert = UIAlertController.alertControllerWithTitle(
        title = request.iosOptions.fallbackButtonText,
        message = null,
        preferredStyle = UIAlertControllerStyleActionSheet,
    )
    request.fallbacks.forEach { fallback ->
        alert.addAction(
            UIAlertAction.actionWithTitle(
                title = fallback.text,
                style = UIAlertActionStyleDefault,
            ) { onSelectFallback(fallback) },
        )
    }
    if (request.allowDeviceCredential) {
        alert.addAction(
            UIAlertAction.actionWithTitle(
                title = request.iosOptions.passcodeButtonText,
                style = UIAlertActionStyleDefault,
            ) { onUsePasscode() },
        )
    }
    alert.addAction(
        UIAlertAction.actionWithTitle(
            title = request.cancelText,
            style = UIAlertActionStyleCancel,
        ) { onCancel() },
    )
    // Required on iPad to avoid an exception when presenting an action sheet.
    alert.popoverPresentationController?.apply {
        sourceView = presenter.view
        val bounds = presenter.view.bounds
        sourceRect = bounds.useContents {
            CGRectMake(origin.x + size.width / 2.0, origin.y + size.height / 2.0, 0.0, 0.0)
        }
        permittedArrowDirections = 0uL
    }
    presenter.presentViewController(alert, animated = true, completion = null)
    return true
}

/** Option 2: native UIKit bottom sheet presenting title, subtitle, summary, primary confirm button, and fallbacks. */
internal fun presentIosReviewSheet(
    request: BiometricRequest,
    onAuthenticate: ((BiometricResult) -> Unit) -> Unit,
    onComplete: (BiometricResult) -> Unit,
): Boolean {
    val presenter = findTopViewController() ?: return false
    val controller = IosBiometricReviewViewController(
        request = request,
        onAuthenticate = onAuthenticate,
        onComplete = onComplete,
    )
    presenter.presentViewController(controller, animated = true, completion = null)
    return true
}

@OptIn(ExperimentalForeignApi::class)
private class IosBiometricReviewViewController(
    private val request: BiometricRequest,
    private val onAuthenticate: ((BiometricResult) -> Unit) -> Unit,
    private val onComplete: (BiometricResult) -> Unit,
) : UIViewController(nibName = null, bundle = null), UIAdaptivePresentationControllerDelegateProtocol {

    private var isAuthenticating = false
    private var completed = false
    private val interactiveButtons = mutableListOf<UIButton>()
    private val contentStack = UIStackView()

    init {
        modalPresentationStyle = UIModalPresentationPageSheet
    }

    override fun viewDidLoad() {
        super.viewDidLoad()
        presentationController?.delegate = this
        view.backgroundColor = UIColor.systemBackgroundColor

        val biometryType = LAContext().run {
            // biometryType stays LABiometryTypeNone until canEvaluatePolicy is called.
            canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)
            biometryType
        }
        val accentColor = request.iosOptions.accentColorArgb?.toRgbaColor()?.let {
            UIColor.colorWithRed(it.red, green = it.green, blue = it.blue, alpha = it.alpha)
        } ?: view.tintColor

        val scrollView = UIScrollView().apply {
            translatesAutoresizingMaskIntoConstraints = false
            alwaysBounceVertical = false
        }
        contentStack.apply {
            translatesAutoresizingMaskIntoConstraints = false
            axis = UILayoutConstraintAxisVertical
            alignment = UIStackViewAlignmentFill
            spacing = 16.0
        }

        contentStack.addArrangedSubview(buildHeaderRow())
        request.summary?.let { contentStack.addArrangedSubview(buildSummaryCard(it)) }
        contentStack.addArrangedSubview(buildConfirmButton(biometryType, accentColor))
        if (request.fallbacks.isNotEmpty()) {
            contentStack.addArrangedSubview(buildFallbacksSection(accentColor))
        }
        contentStack.addArrangedSubview(buildCancelButton())

        view.addSubview(scrollView)
        scrollView.addSubview(contentStack)

        NSLayoutConstraint.activateConstraints(
            listOf(
                scrollView.topAnchor.constraintEqualToAnchor(view.topAnchor),
                scrollView.leadingAnchor.constraintEqualToAnchor(view.leadingAnchor),
                scrollView.trailingAnchor.constraintEqualToAnchor(view.trailingAnchor),
                scrollView.bottomAnchor.constraintEqualToAnchor(view.bottomAnchor),
                contentStack.topAnchor.constraintEqualToAnchor(scrollView.contentLayoutGuide.topAnchor, constant = 24.0),
                contentStack.leadingAnchor.constraintEqualToAnchor(
                    scrollView.contentLayoutGuide.leadingAnchor,
                    constant = 20.0,
                ),
                contentStack.trailingAnchor.constraintEqualToAnchor(
                    scrollView.contentLayoutGuide.trailingAnchor,
                    constant = -20.0,
                ),
                contentStack.bottomAnchor.constraintEqualToAnchor(
                    scrollView.contentLayoutGuide.bottomAnchor,
                    constant = -24.0,
                ),
                contentStack.widthAnchor.constraintEqualToAnchor(
                    scrollView.frameLayoutGuide.widthAnchor,
                    constant = -40.0,
                ),
            ),
        )

        configureSheetPresentation()
    }

    private fun configureSheetPresentation() {
        val major = iosMajorVersion()
        if (major < 15) return
        sheetPresentationController?.apply {
            prefersGrabberVisible = true
            prefersScrollingExpandsWhenScrolledToEdge = false
            preferredCornerRadius = 24.0
            detents = if (major >= 16) {
                val fitDetent = UISheetPresentationControllerDetent.customDetentWithIdentifier(
                    identifier = "biometricReviewFit",
                ) { context ->
                    val width = view.bounds.useContents { size.width }.takeIf { it > 0.0 }
                        ?: UIScreen.mainScreen.bounds.useContents { size.width }
                    val contentWidth = (width - 40.0).coerceAtLeast(100.0)
                    val measured = contentStack.systemLayoutSizeFittingSize(
                        targetSize = CGSizeMake(contentWidth, 0.0),
                        withHorizontalFittingPriority = UILayoutPriorityRequired,
                        verticalFittingPriority = UILayoutPriorityFittingSizeLevel,
                    ).useContents { height }
                    val desired = measured + 48.0
                    minOf(desired, context?.maximumDetentValue ?: desired)
                }
                listOf(fitDetent, UISheetPresentationControllerDetent.largeDetent())
            } else {
                listOf(
                    UISheetPresentationControllerDetent.mediumDetent(),
                    UISheetPresentationControllerDetent.largeDetent(),
                )
            }
        }
    }

    private fun buildHeaderRow(): UIView {
        val titlesStack = UIStackView().apply {
            axis = UILayoutConstraintAxisVertical
            alignment = UIStackViewAlignmentFill
            spacing = 4.0
        }
        val titleLabel = UILabel().apply {
            text = request.title
            font = UIFont.preferredFontForTextStyle(UIFontTextStyleTitle3)
            adjustsFontForContentSizeCategory = true
            textColor = UIColor.labelColor
            numberOfLines = 0
        }
        titlesStack.addArrangedSubview(titleLabel)
        request.subtitle?.let { subtitle ->
            val subtitleLabel = UILabel().apply {
                text = subtitle
                font = UIFont.preferredFontForTextStyle(UIFontTextStyleSubheadline)
                adjustsFontForContentSizeCategory = true
                textColor = UIColor.secondaryLabelColor
                numberOfLines = 0
            }
            titlesStack.addArrangedSubview(subtitleLabel)
        }

        val closeButton = UIButton.buttonWithType(UIButtonTypeSystem).apply {
            translatesAutoresizingMaskIntoConstraints = false
            setImage(UIImage.systemImageNamed("xmark.circle.fill"), forState = 0uL)
            tintColor = UIColor.tertiaryLabelColor
            accessibilityLabel = request.cancelText
            addAction(
                UIAction.actionWithHandler {
                    if (!isAuthenticating) dismissAndComplete(BiometricResult.Canceled)
                },
                forControlEvents = UIControlEventTouchUpInside,
            )
        }
        NSLayoutConstraint.activateConstraints(
            listOf(
                closeButton.widthAnchor.constraintEqualToConstant(32.0),
                closeButton.heightAnchor.constraintEqualToConstant(32.0),
            ),
        )
        interactiveButtons.add(closeButton)

        return UIStackView().apply {
            axis = UILayoutConstraintAxisHorizontal
            alignment = UIStackViewAlignmentTop
            spacing = 12.0
            addArrangedSubview(titlesStack)
            addArrangedSubview(closeButton)
        }
    }

    private fun buildSummaryCard(summary: BiometricSummary): UIView {
        val card = UIView().apply {
            backgroundColor = UIColor.secondarySystemBackgroundColor
            layer.cornerRadius = 14.0
            clipsToBounds = true
        }
        val stack = UIStackView().apply {
            translatesAutoresizingMaskIntoConstraints = false
            axis = UILayoutConstraintAxisVertical
            alignment = UIStackViewAlignmentFill
            spacing = 6.0
        }
        summary.title?.let { heading ->
            stack.addArrangedSubview(
                UILabel().apply {
                    text = heading
                    font = UIFont.preferredFontForTextStyle(UIFontTextStyleFootnote)
                    adjustsFontForContentSizeCategory = true
                    textColor = UIColor.secondaryLabelColor
                    numberOfLines = 0
                },
            )
        }
        summary.items.forEach { item ->
            stack.addArrangedSubview(
                UILabel().apply {
                    text = if (summary.bulleted) "• $item" else item
                    font = UIFont.preferredFontForTextStyle(UIFontTextStyleSubheadline)
                    adjustsFontForContentSizeCategory = true
                    textColor = UIColor.labelColor
                    numberOfLines = 0
                },
            )
        }
        card.addSubview(stack)
        NSLayoutConstraint.activateConstraints(
            listOf(
                stack.topAnchor.constraintEqualToAnchor(card.topAnchor, constant = 16.0),
                stack.leadingAnchor.constraintEqualToAnchor(card.leadingAnchor, constant = 16.0),
                stack.trailingAnchor.constraintEqualToAnchor(card.trailingAnchor, constant = -16.0),
                stack.bottomAnchor.constraintEqualToAnchor(card.bottomAnchor, constant = -16.0),
            ),
        )
        return card
    }

    private fun buildConfirmButton(biometryType: Long, accentColor: UIColor): UIView {
        val labelText = request.iosOptions.confirmButtonText ?: defaultConfirmLabel(biometryType)
        val button = UIButton.buttonWithType(UIButtonTypeSystem).apply {
            translatesAutoresizingMaskIntoConstraints = false
            backgroundColor = accentColor
            layer.cornerRadius = 14.0
            clipsToBounds = true
            accessibilityLabel = labelText
        }
        val row = UIStackView().apply {
            translatesAutoresizingMaskIntoConstraints = false
            userInteractionEnabled = false
            axis = UILayoutConstraintAxisHorizontal
            alignment = UIStackViewAlignmentCenter
            spacing = 8.0
        }
        val iconView = UIImageView(image = UIImage.systemImageNamed(defaultBiometrySymbol(biometryType))).apply {
            translatesAutoresizingMaskIntoConstraints = false
            tintColor = UIColor.whiteColor
            contentMode = UIViewContentMode.UIViewContentModeScaleAspectFit
        }
        val textLabel = UILabel().apply {
            text = labelText
            font = UIFont.preferredFontForTextStyle(UIFontTextStyleHeadline)
            adjustsFontForContentSizeCategory = true
            textColor = UIColor.whiteColor
        }
        row.addArrangedSubview(iconView)
        row.addArrangedSubview(textLabel)
        button.addSubview(row)

        NSLayoutConstraint.activateConstraints(
            listOf(
                button.heightAnchor.constraintGreaterThanOrEqualToConstant(50.0),
                iconView.widthAnchor.constraintEqualToConstant(22.0),
                iconView.heightAnchor.constraintEqualToConstant(22.0),
                row.centerXAnchor.constraintEqualToAnchor(button.centerXAnchor),
                row.centerYAnchor.constraintEqualToAnchor(button.centerYAnchor),
                row.leadingAnchor.constraintGreaterThanOrEqualToAnchor(button.leadingAnchor, constant = 16.0),
                row.trailingAnchor.constraintLessThanOrEqualToAnchor(button.trailingAnchor, constant = -16.0),
            ),
        )

        button.addAction(
            UIAction.actionWithHandler {
                if (isAuthenticating) return@actionWithHandler
                setAuthenticating(true)
                onAuthenticate { result ->
                    setAuthenticating(false)
                    if (reviewSheetActionFor(result) == ReviewAuthAction.DismissAndEmit) {
                        dismissAndComplete(result)
                    }
                }
            },
            forControlEvents = UIControlEventTouchUpInside,
        )
        interactiveButtons.add(button)
        return button
    }

    private fun buildFallbacksSection(accentColor: UIColor): UIView {
        val section = UIStackView().apply {
            axis = UILayoutConstraintAxisVertical
            alignment = UIStackViewAlignmentFill
            spacing = 8.0
        }
        section.addArrangedSubview(
            UILabel().apply {
                text = request.iosOptions.fallbackButtonText
                font = UIFont.preferredFontForTextStyle(UIFontTextStyleFootnote)
                adjustsFontForContentSizeCategory = true
                textColor = UIColor.secondaryLabelColor
            },
        )
        val group = UIView().apply {
            backgroundColor = UIColor.secondarySystemBackgroundColor
            layer.cornerRadius = 14.0
            clipsToBounds = true
        }
        val rows = UIStackView().apply {
            translatesAutoresizingMaskIntoConstraints = false
            axis = UILayoutConstraintAxisVertical
            alignment = UIStackViewAlignmentFill
            spacing = 0.0
        }
        request.fallbacks.forEachIndexed { index, fallback ->
            if (index > 0) {
                val divider = UIView().apply {
                    translatesAutoresizingMaskIntoConstraints = false
                    backgroundColor = UIColor.separatorColor
                }
                divider.heightAnchor.constraintEqualToConstant(0.5).active = true
                rows.addArrangedSubview(divider)
            }
            rows.addArrangedSubview(buildFallbackRow(fallback, accentColor))
        }
        group.addSubview(rows)
        NSLayoutConstraint.activateConstraints(
            listOf(
                rows.topAnchor.constraintEqualToAnchor(group.topAnchor),
                rows.leadingAnchor.constraintEqualToAnchor(group.leadingAnchor),
                rows.trailingAnchor.constraintEqualToAnchor(group.trailingAnchor),
                rows.bottomAnchor.constraintEqualToAnchor(group.bottomAnchor),
            ),
        )
        section.addArrangedSubview(group)
        return section
    }

    private fun buildFallbackRow(fallback: BiometricFallback, accentColor: UIColor): UIButton {
        val button = UIButton.buttonWithType(UIButtonTypeSystem).apply {
            translatesAutoresizingMaskIntoConstraints = false
            accessibilityLabel = fallback.text
        }
        val row = UIStackView().apply {
            translatesAutoresizingMaskIntoConstraints = false
            userInteractionEnabled = false
            axis = UILayoutConstraintAxisHorizontal
            alignment = UIStackViewAlignmentCenter
            spacing = 12.0
        }
        val leadingIcon = UIImageView(image = UIImage.systemImageNamed(fallback.icon.toSfSymbolName())).apply {
            translatesAutoresizingMaskIntoConstraints = false
            tintColor = accentColor
            contentMode = UIViewContentMode.UIViewContentModeScaleAspectFit
        }
        val label = UILabel().apply {
            text = fallback.text
            font = UIFont.preferredFontForTextStyle(UIFontTextStyleBody)
            adjustsFontForContentSizeCategory = true
            textColor = UIColor.labelColor
            numberOfLines = 0
        }
        val chevron = UIImageView(image = UIImage.systemImageNamed("chevron.right")).apply {
            translatesAutoresizingMaskIntoConstraints = false
            tintColor = UIColor.tertiaryLabelColor
            contentMode = UIViewContentMode.UIViewContentModeScaleAspectFit
        }
        row.addArrangedSubview(leadingIcon)
        row.addArrangedSubview(label)
        row.addArrangedSubview(chevron)
        button.addSubview(row)

        NSLayoutConstraint.activateConstraints(
            listOf(
                button.heightAnchor.constraintGreaterThanOrEqualToConstant(48.0),
                leadingIcon.widthAnchor.constraintEqualToConstant(22.0),
                leadingIcon.heightAnchor.constraintEqualToConstant(22.0),
                chevron.widthAnchor.constraintEqualToConstant(12.0),
                chevron.heightAnchor.constraintEqualToConstant(16.0),
                row.topAnchor.constraintEqualToAnchor(button.topAnchor, constant = 12.0),
                row.leadingAnchor.constraintEqualToAnchor(button.leadingAnchor, constant = 16.0),
                row.trailingAnchor.constraintEqualToAnchor(button.trailingAnchor, constant = -16.0),
                row.bottomAnchor.constraintEqualToAnchor(button.bottomAnchor, constant = -12.0),
            ),
        )

        button.addAction(
            UIAction.actionWithHandler {
                if (!isAuthenticating) dismissAndComplete(BiometricResult.FallbackSelected(fallback))
            },
            forControlEvents = UIControlEventTouchUpInside,
        )
        interactiveButtons.add(button)
        return button
    }

    private fun buildCancelButton(): UIButton {
        val button = UIButton.buttonWithType(UIButtonTypeSystem).apply {
            translatesAutoresizingMaskIntoConstraints = false
            setTitle(request.cancelText, forState = 0uL)
            setTitleColor(UIColor.secondaryLabelColor, forState = 0uL)
            titleLabel?.font = UIFont.preferredFontForTextStyle(UIFontTextStyleBody)
            titleLabel?.adjustsFontForContentSizeCategory = true
            addAction(
                UIAction.actionWithHandler {
                    if (!isAuthenticating) dismissAndComplete(BiometricResult.Canceled)
                },
                forControlEvents = UIControlEventTouchUpInside,
            )
        }
        button.heightAnchor.constraintGreaterThanOrEqualToConstant(44.0).active = true
        interactiveButtons.add(button)
        return button
    }

    private fun setAuthenticating(authenticating: Boolean) {
        isAuthenticating = authenticating
        val alpha = if (authenticating) 0.6 else 1.0
        interactiveButtons.forEach {
            it.enabled = !authenticating
            it.alpha = alpha
        }
    }

    private fun dismissAndComplete(result: BiometricResult) {
        if (completed) return
        completed = true
        dismissViewControllerAnimated(true) { onComplete(result) }
    }

    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
        if (!completed) {
            completed = true
            onComplete(BiometricResult.Canceled)
        }
    }
}
