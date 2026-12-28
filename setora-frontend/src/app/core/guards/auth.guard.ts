import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { BusinessService } from '../services/business.service';
import { UserService } from '../services/user.service';
import { UserRole } from '../models/enums/user-role.model';

export const authGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  await auth.ready;
  if (auth.isAuthenticated()) return true;

  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

// Pagini publice: lasă pe oricine, dar așteaptă restaurarea sesiunii,
// ca pagina să știe de la început dacă utilizatorul e logat.
export const sessionReadyGuard: CanActivateFn = async () => {
  await inject(AuthService).ready;
  return true;
};

export const guestGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  await auth.ready;
  if (!auth.isAuthenticated()) return true;

  return router.createUrlTree(['/discover']);
};

export const roleGuard: CanActivateFn = async (route) => {
  const auth = inject(AuthService);
  const users = inject(UserService);
  const router = inject(Router);

  await auth.ready;
  if (!auth.isAuthenticated()) return router.createUrlTree(['/login']);

  const allowed = (route.data['roles'] as UserRole[] | undefined) ?? [];
  const role = users.role();
  if (role && allowed.includes(role)) return true;

  return router.createUrlTree(['/discover']);
};

export const hasBusinessGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const users = inject(UserService);
  const businesses = inject(BusinessService);
  const router = inject(Router);

  await auth.ready;
  if (!auth.isAuthenticated()) return router.createUrlTree(['/login']);

  const uid = users.currentUser()?.id ?? null;
  const hasOwned = await firstValueFrom(businesses.ensureOwnedStatus(uid));
  return hasOwned ? true : router.createUrlTree(['/my-businesses']);
};
