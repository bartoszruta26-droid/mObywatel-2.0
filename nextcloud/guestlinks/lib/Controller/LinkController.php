<?php
// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
declare(strict_types=1);

namespace OCA\GuestLinks\Controller;

use OCP\AppFramework\Http\Attribute\NoAdminRequired;
use OCP\AppFramework\Http\DataResponse;
use OCP\AppFramework\OCSController;
use OCP\Constants;
use OCP\EventDispatcher\IEventDispatcher;
use OCP\Files\IRootFolder;
use OCP\IRequest;
use OCP\IURLGenerator;
use OCP\IUserSession;
use OCP\Share\Events\BeforeShareCreatedEvent;
use OCP\Share\IManager;
use OCP\Share\IShare;

final class LinkController extends OCSController {
    public function __construct(
        IRequest $request,
        private IUserSession $session,
        private IRootFolder $root,
        private IManager $shares,
        private IEventDispatcher $events,
        private IURLGenerator $urls,
    ) {
        parent::__construct('guestlinks', $request);
    }

    #[NoAdminRequired]
    public function create(string $path, int $seconds = 7200, string $password = ''): DataResponse {
        $user = $this->session->getUser();
        if (!$user || !$this->shares->shareApiEnabled() || !$this->shares->shareApiAllowLinks($user)
            || $this->shares->sharingDisabledForUser($user->getUID())) {
            return new DataResponse([], 403);
        }
        if (!in_array($seconds, [1800, 7200, 86400], true) || str_contains($path, '\\')
            || array_intersect(['', '.', '..'], explode('/', $path))) {
            return new DataResponse([], 400);
        }
        $uid = $user->getUID();
        $node = $this->root->getUserFolder($uid)->get($path);
        if (!$node->isShareable() || !$node->isReadable()) {
            return new DataResponse([], 403);
        }
        $expires = time() + $seconds;
        $share = $this->shares->newShare();
        $share->setNode($node);
        $share->setShareType(IShare::TYPE_LINK);
        $share->setSharedBy($uid);
        $share->setPermissions(Constants::PERMISSION_READ);
        $share->setExpirationDate(new \DateTime('@' . $expires));
        if ($password !== '') {
            $share->setPassword($password);
        }

        // Core validates policy and rounds to end-of-day. Only shorten this request's share.
        $limit = static function (BeforeShareCreatedEvent $event) use ($share, $expires): void {
            if ($event->getShare() === $share) {
                if (($share->getExpirationDate()?->getTimestamp() ?? 0) < $expires) {
                    throw new \RuntimeException('Incompatible expiration policy');
                }
                $share->setExpirationDate(new \DateTime('@' . $expires));
            }
        };
        $this->events->addListener(BeforeShareCreatedEvent::class, $limit);
        try {
            $created = $this->shares->createShare($share);
        } finally {
            $this->events->removeListener(BeforeShareCreatedEvent::class, $limit);
        }
        try {
            $token = $created->getToken();
            $saved = $this->shares->getShareByToken($token);
            if ($saved->getExpirationDate()?->getTimestamp() !== $expires
                || $saved->getPermissions() !== Constants::PERMISSION_READ
                || ($password !== '' && !$saved->getPassword())) {
                throw new \RuntimeException('Unsafe share');
            }
            $url = $this->urls->linkToRouteAbsolute('files_sharing.sharecontroller.showShare', ['token' => $token]);
            return new DataResponse(['id' => $saved->getId(), 'url' => $url, 'expiresAt' => $expires]);
        } catch (\Throwable $error) {
            $this->shares->deleteShare($created);
            return new DataResponse([], 503);
        }
    }
}
