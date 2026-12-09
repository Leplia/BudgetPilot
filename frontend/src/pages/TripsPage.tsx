import { Link } from 'react-router-dom';
import { Icon } from '../components/Icon';

/**
 * Поездки — будущий микросервис travelservice (docs/API.md): поездки, статьи расходов в местной валюте,
 * пересчёт по курсу. Пока сервиса нет, страница показывает, что раздел в разработке.
 */
export function TripsPage() {
  return (
    <>
      <div className="page-header">
        <div>
          <h1>Поездки</h1>
          <p>Планирование путешествий</p>
        </div>
      </div>
      <div className="card coming-soon">
        <div className="coming-soon-icon"><Icon name="plane" size={44} /></div>
        <span className="badge badge-warning">В разработке</span>
        <h2 className="mt-16">Скоро будет</h2>
        <p className="muted mt-8" style={{ maxWidth: 560 }}>
          Здесь появится планирование путешествий: маршрут и даты, бюджет поездки, статьи расходов в местной валюте с
          пересчётом по курсу, отметки «оплачено» и участники поездки. Раздел выделяется в отдельный сервис и пока
          недоступен.
        </p>
        <div className="coming-soon-list mt-24">
          <div><Icon name="map" /> Направление и даты</div>
          <div><Icon name="exchange" /> Траты в местной валюте</div>
          <div><Icon name="receipt" /> Статьи расходов и оплаты</div>
          <div><Icon name="users" /> Кто едет</div>
        </div>
        <div className="alert alert-info mt-24" style={{ textAlign: 'left' }}>
          Уже сейчас поездку можно вести как отдельную группу: снимите галочку «В группе есть доходы» при создании — группа
          будет считать только траты, а бронирования можно запланировать в «Планах».
        </div>
        <Link to="/groups" className="btn mt-16">
          Создать группу для поездки
        </Link>
      </div>
    </>
  );
}
