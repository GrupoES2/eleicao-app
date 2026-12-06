import '@angular/compiler';
import { bootstrapApplication } from '@angular/platform-browser';
import {
  RouteReuseStrategy,
  provideRouter,
  withComponentInputBinding,
  withPreloading,
  PreloadAllModules,
} from '@angular/router';
import { IonicRouteStrategy, provideIonicAngular } from '@ionic/angular';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { authInterceptor } from './app/guards/auth.interceptor';
import { addIcons } from 'ionicons';
import { 
  settingsOutline, 
  personAddOutline, 
  barChartOutline, 
  addOutline, 
  trashBinOutline, 
  refreshOutline,
  pencilOutline,
  eyeOutline,
  eyeOffOutline,
  logOutOutline,
  personCircleOutline,
  keyOutline,
  informationCircleOutline
} from 'ionicons/icons';

import { AppComponent } from './app/app.component';
import { routes } from './app/app.routes';
addIcons({
  'settings-outline': settingsOutline,
  'person-add-outline': personAddOutline,
  'bar-chart-outline': barChartOutline,
  'add-outline': addOutline,
  'trash-bin-outline': trashBinOutline,
  'refresh-outline': refreshOutline,
  'pencil-outline': pencilOutline,
  'eye-outline': eyeOutline,
  'eye-off-outline': eyeOffOutline,
  'log-out-outline': logOutOutline,
  'person-circle-outline': personCircleOutline,
  'key-outline': keyOutline,
  'information-circle-outline': informationCircleOutline
});

bootstrapApplication(AppComponent, {
  providers: [
    { provide: RouteReuseStrategy, useClass: IonicRouteStrategy },
    provideIonicAngular(),
    provideRouter(routes, withPreloading(PreloadAllModules), withComponentInputBinding()),
    provideHttpClient(withInterceptors([authInterceptor]))
  ],
});
