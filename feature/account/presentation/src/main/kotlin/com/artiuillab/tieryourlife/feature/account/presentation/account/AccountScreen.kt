package com.artiuillab.tieryourlife.feature.account.presentation.account

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.BarredScreen
import com.artiuillab.tieryourlife.core.theme.layout.ContentWidth
import com.artiuillab.tieryourlife.core.theme.layout.atMost
import com.artiuillab.tieryourlife.core.theme.layout.topBarHeight
import com.artiuillab.tieryourlife.core.theme.preview.TierYourLifeDevicePreviews
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.model.FaceCrop
import com.artiuillab.tieryourlife.feature.account.presentation.R
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.AccountWords
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.CloseIcon
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.FaceSheet
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.MergePicker
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.NicknameDialog
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.SignInPitch
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.SignedInPanel
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.previewAccountGuestState
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.previewAccountSignedInState
import com.artiuillab.tieryourlife.feature.account.presentation.account.components.previewAccountSigningInState
import com.artiuillab.tieryourlife.feature.account.presentation.account.face.FacePositioner
import com.artiuillab.tieryourlife.feature.account.presentation.signin.rememberGoogleCredential
import kotlinx.coroutines.launch
import com.artiuillab.tieryourlife.core.theme.R as ThemeR

@Composable
fun AccountScreen(
    onClose: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
    /** Google's sheet at once, and [onClose] as soon as it is done; the page itself shows only when something is to be said or asked. */
    atOnce: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val googleCredential = rememberGoogleCredential()
    val quiet = atOnce && signInAtOnce(state, onSignIn = { viewModel.signIn { googleCredential.request(context) } }, onOver = onClose)
    val fromThisPhone = stringResource(R.string.merge_name_suffix)
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.face.position(uri.toString(), fromGallery = true)
    }

    AccountScreenContent(
        state = state,
        quiet = quiet,
        onClose = onClose,
        onSignIn = { viewModel.signIn { googleCredential.request(context) } },
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        onSetName = viewModel::setDisplayName,
        onChooseFace = { url -> if (url == null) viewModel.face.wearLetter() else viewModel.face.position(url, fromGallery = false) },
        onCancelPositioning = viewModel.face::cancelPositioning,
        onConfirmPosition = viewModel.face::confirmPosition,
        onPickPhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onWearOwnPhoto = viewModel.face::wearOwnPhoto,
        onRemoveOwnPhoto = viewModel.face::removeOwnPhoto,
        onUndoRemovePhoto = viewModel.face::undoRemove,
        onNoticeShown = viewModel::dismissNotice,
        onMoveGuestBoardsIn = { viewModel.moveGuestBoardsIn(fromThisPhone) },
        onKeepGuestBoardsHere = viewModel::keepGuestBoardsHere,
    )
}

/** Asks once; true while Google's sheet speaks for the page, which stays empty behind it. */
@Composable
internal fun signInAtOnce(state: AccountUiState, onSignIn: () -> Unit, onOver: () -> Unit): Boolean {
    var asked by rememberSaveable { mutableStateOf(false) }
    // Drawn again after the process died, there is no sheet any more: the page takes over.
    var quiet by remember { mutableStateOf(!asked) }
    val ask by rememberUpdatedState(onSignIn)
    val over by rememberUpdatedState(onOver)
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            ask()
        }
    }
    LaunchedEffect(state.notice, state.signInOver) {
        if (state.notice != null) quiet = false
        if (state.signInOver) over()
    }
    return quiet
}

@Composable
internal fun AccountScreenContent(
    state: AccountUiState,
    onClose: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    /** Nothing but the way out and a question that must be answered. */
    quiet: Boolean = false,
    onDeleteAccount: () -> Unit = {},
    onSetName: (String) -> Unit = {},
    onChooseFace: (String?) -> Unit = {},
    onPickPhoto: () -> Unit = {},
    onCancelPositioning: () -> Unit = {},
    onConfirmPosition: (FaceCrop?) -> Unit = {},
    onWearOwnPhoto: () -> Unit = {},
    onRemoveOwnPhoto: () -> Unit = {},
    onUndoRemovePhoto: () -> Unit = {},
    onNoticeShown: () -> Unit = {},
    onMoveGuestBoardsIn: () -> Unit = {},
    onKeepGuestBoardsHere: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var nicknameDialogVisible by rememberSaveable { mutableStateOf(false) }
    var faceSheetVisible by rememberSaveable { mutableStateOf(false) }
    val noticeText = state.notice?.let { stringResource(it.messageRes()) }
    val undo = stringResource(R.string.account_face_undo)
    val offering = rememberCoroutineScope()
    val undoRemove by rememberUpdatedState(onUndoRemovePhoto)

    LaunchedEffect(state.notice) {
        if (noticeText != null) {
            if (state.notice == AccountNotice.PhotoRemoved) {
                // Offered outside this effect: clearing the notice restarts it, which cancelled the offer
                // before it showed (QA D16). Cleared at once, so a notice that follows is not lost behind it.
                offering.launch {
                    val answer = snackbarHostState.showSnackbar(noticeText, actionLabel = undo, duration = SnackbarDuration.Long)
                    if (answer == SnackbarResult.ActionPerformed) undoRemove()
                }
                onNoticeShown()
            } else {
                snackbarHostState.showSnackbar(noticeText)
                onNoticeShown()
            }
        }
    }

    // Leaving the question unanswered would keep syncing stopped until the app restarts.
    BackHandler(enabled = state.merge != null, onBack = onKeepGuestBoardsHere)

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxSize()
                .testTag(AccountTestTags.SCREEN),
        ) {
            BarredScreen(
                bar = {
                    CloseBar(if (state.merge != null) onKeepGuestBoardsHere else onClose)
                },
            ) {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .atMost(ContentWidth.Reading)
                            .align(Alignment.CenterHorizontally)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp)
                            .padding(top = 8.dp, bottom = 32.dp),
                    ) {
                        val merge = state.merge
                        when {
                            // Before anything is moved or sent, so closing it
                            // leaves the boards where they were.
                            merge != null -> MergePicker(
                                question = merge,
                                onMoveIn = onMoveGuestBoardsIn,
                                onKeepHere = onKeepGuestBoardsHere,
                            )

                            quiet -> Unit

                            else -> when (val account = state.account) {
                            // Painting either panel before Firebase answers means
                            // painting the wrong one and swapping it a frame later.
                            Account.Unknown -> Unit

                            Account.Guest -> SignInPitch(
                                signingIn = state.signingIn,
                                onSignIn = onSignIn,
                                onNotNow = onClose,
                            )

                            is Account.SignedIn -> SignedInPanel(
                                email = account.email,
                                photoUrl = state.shownFace,
                                displayName = account.displayName,
                                publicListCount = state.publicListCount,
                                credits = state.credits,
                                onEditName = { nicknameDialogVisible = true },
                                onEditFace = { faceSheetVisible = true },
                                onDone = onClose,
                                onSignOut = onSignOut,
                                onDeleteAccount = onDeleteAccount,
                                deleting = state.deleting,
                                signingOut = state.signingOut,
                                makingFace = state.makingFace,
                                photoCrop = state.shownFaceCrop,
                            )
                            }
                        }
                    }
                }
            }
        }

        val signedIn = state.account as? Account.SignedIn
        if (nicknameDialogVisible && signedIn != null) {
            NicknameDialog(
                current = signedIn.displayName.orEmpty(),
                onDismiss = { nicknameDialogVisible = false },
                onSave = {
                    onSetName(it)
                    nicknameDialogVisible = false
                },
            )
        }

        if (faceSheetVisible && signedIn != null) {
            FaceSheet(
                current = state.faceInSheet,
                ownPhoto = state.ownFace,
                cardImages = state.faceChoices,
                name = signedIn.displayName,
                onDismiss = { faceSheetVisible = false },
                onChoose = {
                    onChooseFace(it)
                    faceSheetVisible = false
                },
                onPickPhoto = {
                    onPickPhoto()
                    faceSheetVisible = false
                },
                onWearOwnPhoto = {
                    onWearOwnPhoto()
                    faceSheetVisible = false
                },
                // Closed, so "Photo removed · Undo" is in sight.
                onRemoveOwnPhoto = {
                    onRemoveOwnPhoto()
                    faceSheetVisible = false
                },
            )
        }

        val positioning = state.positioning
        if (positioning != null && signedIn != null) {
            FacePositioner(source = positioning.sourceUri, onCancel = onCancelPositioning, onConfirm = onConfirmPosition)
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .fillMaxSize()
                .wrapContentHeight(Alignment.Bottom)
                .navigationBarsPadding()
                .testTag(AccountTestTags.NOTICE),
        )
    }
}

@Composable
private fun CloseBar(onClose: () -> Unit) {
    val closeDescription = stringResource(R.string.account_cd_close)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(topBarHeight())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = closeDescription }
                .testTag(AccountTestTags.CLOSE),
        ) {
            CloseIcon(24.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun AccountNotice.messageRes(): Int = when (this) {
    AccountNotice.SignInFailed -> R.string.account_error_sign_in_failed
    AccountNotice.NoGoogleAccount -> R.string.account_error_no_google_account
    AccountNotice.SignInUnavailable -> R.string.account_error_unavailable
    AccountNotice.SignedInToExistingAccount -> AccountWords.existingAccount
    AccountNotice.FaceNotMade -> R.string.account_error_face_not_made
    AccountNotice.FaceUnchecked -> ThemeR.string.refusal_picture_unchecked
    AccountNotice.FacesCheckedToday -> ThemeR.string.refusal_pictures_checked_today
    AccountNotice.FaceNotSaved -> R.string.account_error_face_not_saved
    AccountNotice.NameNotSaved -> R.string.account_error_name_not_saved
    AccountNotice.PhotoRemoved -> R.string.account_face_photo_removed
    AccountNotice.NotDeleted -> R.string.account_error_not_deleted
    AccountNotice.BoardsNotCopied -> R.string.account_error_boards_not_copied
}

@TierYourLifeDevicePreviews
@Composable
private fun AccountScreenGuestLightPreview() = TierYourLifeTheme(false) {
    AccountScreenContent(state = previewAccountGuestState, onClose = {}, onSignIn = {}, onSignOut = {})
}

@TierYourLifeDevicePreviews
@Composable
private fun AccountScreenGuestDarkPreview() = TierYourLifeTheme(true) {
    AccountScreenContent(state = previewAccountGuestState, onClose = {}, onSignIn = {}, onSignOut = {})
}

@Preview(name = "Signed in", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
private fun AccountScreenSignedInPreview() = TierYourLifeTheme {
    AccountScreenContent(state = previewAccountSignedInState, onClose = {}, onSignIn = {}, onSignOut = {})
}

@Preview(name = "Signed in, dark", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
private fun AccountScreenSignedInDarkPreview() = TierYourLifeTheme(true) {
    AccountScreenContent(state = previewAccountSignedInState, onClose = {}, onSignIn = {}, onSignOut = {})
}

@Preview(name = "Signing in", device = "id:pixel_9", showBackground = true, showSystemUi = true)
@Composable
private fun AccountScreenSigningInPreview() = TierYourLifeTheme {
    AccountScreenContent(state = previewAccountSigningInState, onClose = {}, onSignIn = {}, onSignOut = {})
}
